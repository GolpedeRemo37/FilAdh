# Preparing and publishing the Update Site

These instructions are for maintainers. End users install through **Help → Update…**; they do not run Maven or the commands on this page.

The prepared 4.2.0 distribution has passed local installation and update tests. It has **not** been uploaded. The public index was empty when inspected on 28 October 2026. Authentication and upload privileges have not been tested.

## Site configuration

| Field | Value |
| --- | --- |
| Name | `FilAdh` |
| Public URL | `https://sites.imagej.net/FilAdh/` |
| Upload host | `webdav:Guillermo_Rey` |
| Directory on host | `.` |

This follows [ImageJ's official setup and upload procedure](https://imagej.net/update-sites/setup#uploading-files-to-your-update-site). The Updater manages checksums, dependency records, versioned filenames and the site index. Copying JARs directly to a public web directory is insufficient. Upload credentials are supplied to the standard WebDAV uploader when publishing; they are not stored in this repository or in the manifest.

## Why the models need explicit registration

The runner searches for weights under `models/FilAdhExact/` and engines under `engines/` relative to Fiji's application root. Those existing paths are preserved. The normal discovery scan concentrates on recognized plugin directories, so copying a `.pt` file into `models/` alone does not register it for publication.

The maintainer tool explicitly registers each file with ImageJ's `FileObject`, computes the official Updater checksum and writes the index using `XMLFileWriter`. The plugin record depends on all four weights, their two metadata files, the extra Java libraries and the platform engine files. ImageJ's platform filter chooses the appropriate engine subset. Local tests install and update a non-JAR resource, including a `.pt` file, and rescan it as an installed managed file.

The separate publication entry point applies these resource dependencies and platform tags **after** the Updater's bytecode scan. This matters: automatic bytecode dependency analysis cannot discover model paths assembled at runtime. A generic upload of only the plugin JAR would omit required assets.

## Build and stage

Use a clean Fiji Latest installation as the baseline, with no FilAdh or extra JDLL libraries installed. This prevents the builder from mistaking an older FilAdh dependency for a Fiji-provided library. Keep a second, disposable Fiji for installation tests and a third clean copy for eventual publication.

From the FilAdh source directory, in PowerShell with JDK 21 selected:

```powershell
.\mvnw.cmd -Pupdate-site clean verify
.\mvnw.cmd -f distribution/pom.xml verify dependency:build-classpath "-Dmdep.outputFile=target/classpath.txt"

$project = (Get-Location).Path
$release = 'D:/FilAdh/FilAdh-4.2.0-release'
$engines = 'D:/FilAdh/runtime-assets/engines'
$baselineFiji = 'D:/FilAdh/clean-Fiji'
$staging = 'D:/FilAdh/staged-4.2.0'
$java = Join-Path $env:JAVA_HOME 'bin/java.exe'
$toolCp = (Join-Path $project 'distribution/target/classes') + ';' + (Get-Content -Raw 'distribution/target/classpath.txt').Trim()

New-Item -ItemType Directory -Force "$release/plugins" | Out-Null
Copy-Item 'target/FilAdh_Fiji.jar' "$release/plugins/FilAdh_Fiji.jar"
Copy-Item 'target/FilAdh_Fiji-sources.jar' "$release/FilAdh_Fiji-sources.jar"
$revision = Get-Date -Format 'yyyyMMddHHmmss'
& $java -cp $toolCp org.filadh.distribution.UpdateSiteTool stage $project $release $engines $baselineFiji $staging $revision
if ($LASTEXITCODE -ne 0) { throw 'Staging failed' }
```

Replace the example drive paths. `$staging` must not already exist. Supply the four original weights and the two original metadata files in the source project's `models/FilAdhExact/`. Their checksums must match `docs/developer/runtime-assets.json`; staging refuses modified weights. The engine source must contain the four supplied platform folders. These assets stay outside the source archive and Git history.

The build profile collects fourteen runtime JARs in `target/runtime-dependencies`. Staging compares those inputs with the baseline Fiji. It refuses different content under the same library filename. If Fiji supplies a different version, it reports `FIJI_PROVIDED_VERSION_CHECK_REQUIRED`; validate that combination before publication. The tested Fiji provided Gson 2.14.0 instead of Maven's 2.10.1. All four model forwards and the example crop ran with Fiji's version.

On Linux or macOS, use `./mvnw`, `java` and the platform's `:` classpath separator. The build tools are portable Java, but the distribution's runtime validation in this task was Windows CPU only.

## Staged files

```text
staged-4.2.0/
  Fiji.app/                  # files to add to a clean Fiji; not a complete application
    plugins/FilAdh_Fiji.jar
    jars/                    # JDLL and two MessagePack libraries
    models/FilAdhExact/       # four unchanged weights and two metadata files
    engines/                 # isolated backend libraries, with platform tags
  site/
    db.xml.gz
    plugins/FilAdh_Fiji.jar-<revision>
    ...                      # the other versioned resources
  manifest.json              # SHA-256, Updater checksum, size, dependencies and platform
  publish-files.txt           # exact relative paths owned by this site
  fiji-provided.txt           # dependencies supplied by the baseline Fiji
  SHA256SUMS.txt
```

There are 38 resource records: one plugin, three extra application libraries, six model files and 28 backend JARs. Windows needs 17 files; the other 21 backend files belong to different platforms. The seven JARs per backend stay isolated under `engines/`. Their older JNA, logging and archive-support libraries must not be moved into the application `jars/` directory.

The `site/` directory is a local test fixture and a reviewable index. It is **not** a replacement for publishing through ImageJ's Updater. The sources JAR is a separate release attachment and is not installed as a plugin.

## Test installation and updates

Use a disposable, freshly extracted Fiji application root (the directory containing `jars/`, `plugins/` and `db.xml.gz`):

```powershell
$testFiji = 'D:/FilAdh/test-Fiji'
& $java -cp $toolCp org.filadh.distribution.UpdateSiteTool install-local "$staging/manifest.json" $testFiji "$staging/site"
if ($LASTEXITCODE -ne 0) { throw 'Installation failed' }
```

The helper starts a read-only server on loopback, downloads with ImageJ's Updater, installs only the current host's platform files, verifies SHA-256 and saves the local index. Its server stops when the command ends. No remote upload is involved. Portable Fiji archives contain launchers for multiple platforms, so the test explicitly selects the host platform rather than installing every backend.

Run Fiji with Java 21, check both menu entries and exercise the models and example data. `distribution/test-support/InstalledFijiSmoke.java` was used for the initial Windows packaging check. The newer [compatibility runner](continuous-integration.md) automates installation, both pipelines, repeated exports, review and an isolated native cache. Both compile probes against the installed Fiji's own `jars/` and `plugins/` classpath. They must not use the Maven classpath or `filadh.models`/`filadh.engines` overrides, because those would hide missing installed dependencies or wrong resource paths. Keep engine JARs out of that application classpath. The initial run used a warm cache; a cold Windows CPU initialization was subsequently validated on 29 October.

For a future update, stage a new build with a later 14-digit revision and run the same installation command against the existing test Fiji. Unchanged model weights should not download again. The focused Maven tests also exercise changed resource bytes and platform filtering. The current release's real update replaced only its plugin JAR; Fiji's installed Updater 2.0.3 then rescanned all 17 files successfully.

## Publish only after explicit authorization

Before a public release, resolve the project/model/native redistribution terms recorded in `LICENSING.md`, confirm account access, and review the staged manifest and test report. No publication or credential check was performed by this task.

Use a **clean publisher Fiji**, not the installation-test client: its FilAdh URL must be the public URL, never the temporary loopback URL. Copy the prepared `Fiji.app/` contents into that publisher copy, preserving paths. This copy is a maintainer workspace; copying all platforms here does not establish runtime support for them.

The following command is the separate, deliberate upload step. Run it only when publication has been authorized:

```powershell
$publisherFiji = 'D:/FilAdh/publisher-Fiji'
Copy-Item "$staging/Fiji.app/*" $publisherFiji -Recurse -Force
& $java -cp $toolCp org.filadh.distribution.PublishUpdateSite "$staging/manifest.json" $publisherFiji --confirm-publish=FilAdh
if ($LASTEXITCODE -ne 0) { throw 'Publication failed; inspect the Updater output before retrying' }
```

The command verifies every payload file against the reviewed manifest, configures `webdav:Guillermo_Rey` and `.`, and delegates authentication, conflict handling and transfer to ImageJ's `CommandLine`/WebDAV uploader. Its explicit confirmation argument is required. Ordinary Maven builds, tests and staging never call it. Keep credentials out of command arguments, shell history and Git.

After the Updater reports a successful upload, check the public site with a separate clean Fiji through **Help → Update…**, restart and verify both commands and their model paths. Inspect that resources and platform tags remain present in the published index. Test a later update on that client before announcing the release. The public index and actual authorization remain external checks; local installation success cannot prove them.

For later versions, update the release version and timestamp deliberately, preserve unchanged asset hashes, regenerate the manifest against a clean current Fiji, rerun compatibility checks and publish through this same explicit step. The supplied tools are scoped to the 4.2.0 manifest; update their version metadata along with the plugin POM for a new software release.
