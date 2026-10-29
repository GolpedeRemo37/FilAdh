#Requires -Version 7.0
[CmdletBinding()]
param(
    [ValidateSet('candidate','published')][string]$Mode='candidate',
    [string]$WorkDirectory,
    [string]$FijiArchive,
    [string]$FijiArchiveSha256,
    [string]$RuntimePayload,
    [string]$LocalSiteDirectory,
    [string]$NativeCacheDirectory,
    [string]$MavenExecutable,
    [string]$MavenRepository,
    [switch]$Offline
)
$ErrorActionPreference='Stop'
$ProgressPreference='SilentlyContinue'
$PSNativeCommandUseErrorActionPreference=$false
$project=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
if(-not $IsWindows -or [Runtime.InteropServices.RuntimeInformation]::OSArchitecture -ne 'X64') { throw 'This native compatibility job is validated only for Windows x86-64.' }
if(-not $env:JAVA_HOME) { throw 'Set JAVA_HOME to a JDK 21 installation.' }
$java=Join-Path $env:JAVA_HOME 'bin/java.exe'
$javac=Join-Path $env:JAVA_HOME 'bin/javac.exe'
if(-not (Test-Path -LiteralPath $javac)) { throw 'JAVA_HOME must point to a JDK, not only a JRE.' }
if(-not $WorkDirectory) { $WorkDirectory=Join-Path $project ('distribution/target/compatibility-'+$Mode+'-'+(Get-Date -Format 'yyyyMMddHHmmss')+'-'+[guid]::NewGuid().ToString('N').Substring(0,6)) }
$work=[IO.Path]::GetFullPath($WorkDirectory)
if(Test-Path -LiteralPath $work) { throw 'Use a new WorkDirectory. Existing installations are never reset or deleted by this script.' }
New-Item -ItemType Directory -Path $work | Out-Null
$report=[ordered]@{mode=$Mode;status='running';stage='prepare';startedUtc=[DateTime]::UtcNow.ToString('o');gitCommit=$env:GITHUB_SHA;platform='Windows x86-64 CPU';installationSource= $(if($Mode -eq 'candidate'){'candidate staged from current source'}elseif($LocalSiteDirectory){'local publication fixture'}else{'https://sites.imagej.net/FilAdh/'});nativeCache= $(if($NativeCacheDirectory){'external warm cache'}else{'new isolated cache'});workDirectory=$work}
$oldCache=@{};foreach($key in @('ENGINE_CACHE_DIR','DJL_CACHE_DIR','PYTORCH_CACHE_DIR')) { $oldCache[$key]=[Environment]::GetEnvironmentVariable($key,'Process') }

function Save-Report { $report | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath (Join-Path $work 'summary.json') -Encoding utf8 }
function Run-Checked([string]$Executable,[string[]]$Arguments,[string]$LogName) {
    $log=Join-Path $work $LogName
    & $Executable @Arguments *> $log
    $code=$LASTEXITCODE
    if($code -ne 0) {
        if($code -eq 4 -and (Get-Content -Raw -LiteralPath $log) -match 'FILADH_NOT_PUBLISHED') { $report.status='not-published' }
        Get-Content -LiteralPath $log -Tail 25 | Write-Host
        throw "Command failed with exit code $code. See $log"
    }
}
function Maven([string[]]$Arguments,[string]$LogName) {
    $all=@('--batch-mode','--no-transfer-progress')
    if($Offline) { $all+='--offline' }
    if($MavenRepository) { $all+=('-Dmaven.repo.local='+[IO.Path]::GetFullPath($MavenRepository)) }
    Run-Checked $script:maven ($all+$Arguments) $LogName
}
function Tool([string[]]$Arguments,[string]$LogName) {
    Run-Checked $java (@('-cp',$script:toolCp,'org.filadh.distribution.FijiCompatibility')+$Arguments) $LogName
}
function Download([string]$Url,[string]$Destination) {
    Invoke-WebRequest -Uri $Url -OutFile $Destination -MaximumRedirection 5
}
function Quote-Java([string]$Value) { return '"'+$Value.Replace('\','/')+'"' }

try {
    Save-Report
    Run-Checked $java @('-version') 'java-version.log'
    if((Get-Content -Raw (Join-Path $work 'java-version.log')) -notmatch 'version "21[\."]') { throw 'Use JDK 21 for this compatibility baseline.' }
    $script:maven=if($MavenExecutable){[IO.Path]::GetFullPath($MavenExecutable)}else{Join-Path $project 'mvnw.cmd'}
    $report.stage='build-maintainer-tools';Save-Report
    Maven @('-f',(Join-Path $project 'distribution/pom.xml'),'verify','dependency:build-classpath','-Dmdep.outputFile=target/classpath.txt') 'maintainer-build.log'
    $script:toolCp=(Join-Path $project 'distribution/target/classes')+';'+(Get-Content -Raw (Join-Path $project 'distribution/target/classpath.txt')).Trim()

    if(($Mode -eq 'published' -and -not $LocalSiteDirectory) -or ($Mode -eq 'candidate' -and -not $RuntimePayload)) {
        $report.stage='check-publication';Save-Report
        Tool @('check-published',(Join-Path $work 'publication-probe')) 'publication-check.log'
    }

    $report.stage='download-fiji';Save-Report
    if($FijiArchive) {
        $archive=(Resolve-Path -LiteralPath $FijiArchive).Path
        if($FijiArchiveSha256 -notmatch '^[a-fA-F0-9]{64}$') { throw 'A local Fiji archive requires its explicit SHA-256.' }
        $expected=$FijiArchiveSha256.ToLowerInvariant();$report.fijiArchiveSource='local archive'
    } else {
        $url='https://downloads.imagej.net/fiji/latest/fiji-latest-portable-nojava.zip'
        $checksumFile=Join-Path $work 'fiji-download.sha256';Download ($url+'.sha256') $checksumFile
        $expected=((Get-Content -Raw $checksumFile).Trim() -split '\s+')[0].ToLowerInvariant()
        if($expected -notmatch '^[a-f0-9]{64}$') { throw 'Invalid official Fiji checksum response.' }
        $archive=Join-Path $work 'fiji.zip';Download $url $archive;$report.fijiArchiveSource=$url
    }
    $actual=(Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash.ToLowerInvariant()
    if($actual -ne $expected) { throw 'Fiji archive SHA-256 mismatch.' }
    $report.fijiArchiveSha256=$actual
    $unpack=Join-Path $work 'application';New-Item -ItemType Directory -Path $unpack | Out-Null
    $zip=[IO.Compression.ZipFile]::OpenRead($archive)
    try { foreach($entry in $zip.Entries) { $target=[IO.Path]::GetFullPath((Join-Path $unpack $entry.FullName));if(-not $target.StartsWith($unpack+[IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase)) { throw 'Archive entry leaves the extraction directory.' } } } finally { $zip.Dispose() }
    [IO.Compression.ZipFile]::ExtractToDirectory($archive,$unpack)
    $roots=@(Get-ChildItem -LiteralPath $unpack -Filter 'db.xml.gz' -Recurse -File | Where-Object { Test-Path -LiteralPath (Join-Path $_.DirectoryName 'jars') })
    if($roots.Count -ne 1) { throw 'Expected exactly one Fiji application root in the archive.' }
    $fiji=$roots[0].DirectoryName;$report.fijiRoot=$fiji
    $report.stage='update-standard-fiji';Save-Report
    Tool @('update-core',$fiji) 'fiji-update.log'
    Tool @('inventory',$fiji,(Join-Path $work 'baseline-libraries.json')) 'baseline-inventory.log'

    $report.stage='install-filadh';Save-Report
    if($Mode -eq 'published') {
        if($RuntimePayload) { throw 'Published mode cannot use a local runtime payload.' }
        if($LocalSiteDirectory) { Tool @('install-local-publication',$fiji,(Resolve-Path -LiteralPath $LocalSiteDirectory).Path) 'filadh-install.log' }
        else { Tool @('install-published',$fiji) 'filadh-install.log' }
    } else {
        if($LocalSiteDirectory) { throw 'LocalSiteDirectory is only for testing the published-mode installer.' }
        Maven @('-f',(Join-Path $project 'pom.xml'),'-Pupdate-site','clean','verify') 'candidate-build.log'
        $assets=Join-Path $work 'runtime-assets'
        if($RuntimePayload) {
            $payload=(Resolve-Path -LiteralPath $RuntimePayload).Path;New-Item -ItemType Directory -Path $assets | Out-Null
            foreach($name in @('models','engines')) {
                if(-not (Test-Path -LiteralPath (Join-Path $payload $name))) { throw "Local runtime payload is missing $name" }
                Copy-Item -LiteralPath (Join-Path $payload $name) -Destination $assets -Recurse
            }
            $report.runtimeAssetsSource='local payload'
        } else { Tool @('fetch-assets',$assets) 'runtime-assets-download.log';$report.runtimeAssetsSource='published FilAdh site' }
        # Build a staging input tree outside the checkout's scientific assets.
        $stageProject=Join-Path $work 'candidate-inputs';$release=Join-Path $work 'candidate-release';$staging=Join-Path $work 'candidate-site'
        New-Item -ItemType Directory -Force -Path "$stageProject/target","$stageProject/docs/developer","$release/plugins" | Out-Null
        Copy-Item -LiteralPath (Join-Path $project 'target/FilAdh_Fiji.jar') -Destination "$stageProject/target/FilAdh_Fiji.jar"
        Copy-Item -LiteralPath (Join-Path $project 'target/FilAdh_Fiji.jar') -Destination "$release/plugins/FilAdh_Fiji.jar"
        Copy-Item -LiteralPath (Join-Path $project 'target/runtime-dependencies') -Destination "$stageProject/target" -Recurse
        Copy-Item -LiteralPath (Join-Path $project 'docs/developer/runtime-assets.json') -Destination "$stageProject/docs/developer/runtime-assets.json"
        Copy-Item -LiteralPath (Join-Path $assets 'models') -Destination $stageProject -Recurse
        $revision=Get-Date -Format 'yyyyMMddHHmmss'
        Run-Checked $java @('-cp',$script:toolCp,'org.filadh.distribution.UpdateSiteTool','stage',$stageProject,$release,(Join-Path $assets 'engines'),$fiji,$staging,$revision) 'candidate-stage.log'
        Run-Checked $java @('-cp',$script:toolCp,'org.filadh.distribution.UpdateSiteTool','install-local',"$staging/manifest.json",$fiji,"$staging/site") 'filadh-install.log'
        Copy-Item -LiteralPath "$staging/manifest.json" -Destination (Join-Path $work 'candidate-manifest.json')
    }

    $report.stage='installed-native-tests';Save-Report
    Tool @('inventory',$fiji,(Join-Path $work 'installed-libraries.json')) 'installed-inventory.log'
    $classpath=(@('jars','plugins') | ForEach-Object {Get-ChildItem -LiteralPath (Join-Path $fiji $_) -Recurse -Filter '*.jar' -File} | Sort-Object FullName | ForEach-Object {$_.FullName.Replace('\','/')}) -join ';'
    $classes=Join-Path $work 'probe-classes';New-Item -ItemType Directory -Path $classes | Out-Null
    $compileArgs=Join-Path $work 'compile.args'
    @('--release','21','-proc:none','-cp',(Quote-Java $classpath),'-d',(Quote-Java $classes),(Quote-Java (Join-Path $project 'distribution/test-support/CompatibilitySmoke.java'))) | Set-Content -LiteralPath $compileArgs -Encoding utf8
    Run-Checked $javac @('@'+$compileArgs) 'probe-compile.log'
    $nativeCache=if($NativeCacheDirectory){(Resolve-Path -LiteralPath $NativeCacheDirectory).Path}else{Join-Path $work 'native-cache'}
    if(-not (Test-Path -LiteralPath $nativeCache)) { New-Item -ItemType Directory -Path $nativeCache | Out-Null }
    $env:ENGINE_CACHE_DIR=$nativeCache;$env:DJL_CACHE_DIR=$nativeCache;$env:PYTORCH_CACHE_DIR=Join-Path $nativeCache 'pytorch'
    $runArgs=Join-Path $work 'run.args';$results=Join-Path $work 'results'
    $weightLock=Get-Content -Raw -LiteralPath (Join-Path $project 'docs/developer/runtime-assets.json') | ConvertFrom-Json
    $expectedModels=Join-Path $work 'expected-models.sha256'
    $weightLock.weights | ForEach-Object { $_.sha256+'  '+$_.file } | Set-Content -LiteralPath $expectedModels -Encoding utf8
    @('-Xmx3g','-Dfiladh.layoutTest=true','-cp',(Quote-Java ($classes+';'+$classpath)),'CompatibilitySmoke',(Quote-Java $fiji),(Quote-Java $results),(Quote-Java $expectedModels)) | Set-Content -LiteralPath $runArgs -Encoding utf8
    Run-Checked $java @('@'+$runArgs) 'native-smoke.log'
    if(-not (Test-Path -LiteralPath (Join-Path $results 'PASS.txt'))) { throw 'Installed test did not produce its completion marker.' }
    $report.pluginSha256=(Get-FileHash -LiteralPath (Join-Path $fiji 'plugins/FilAdh_Fiji.jar')).Hash.ToLowerInvariant()
    $nativeFiles=@(Get-ChildItem -LiteralPath $nativeCache -Recurse -File -Filter '*.dll' | ForEach-Object {[ordered]@{path=[IO.Path]::GetRelativePath($nativeCache,$_.FullName);sha256=(Get-FileHash -LiteralPath $_.FullName).Hash.ToLowerInvariant()}})
    $nativeFiles | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $work 'native-cache-inventory.json') -Encoding utf8
    if(-not $NativeCacheDirectory -and $nativeFiles.Count -eq 0) { throw 'Cold-cache run produced no native DLLs in its isolated cache; cache isolation is not established.' }
    $report.status='passed';$report.stage='complete';Write-Host "COMPATIBILITY PASSED: $Mode -- $work"
} catch {
    if($report.status -ne 'not-published') { $report.status='failed' }
    $report.error=$_.Exception.Message
    throw
} finally {
    foreach($key in $oldCache.Keys) { [Environment]::SetEnvironmentVariable($key,$oldCache[$key],'Process') }
    $report.finishedUtc=[DateTime]::UtcNow.ToString('o');Save-Report
}
