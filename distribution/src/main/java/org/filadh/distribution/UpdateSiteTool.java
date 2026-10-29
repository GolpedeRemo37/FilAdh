package org.filadh.distribution;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.imagej.updater.*;
import net.imagej.updater.util.UpdaterUtil;
import net.imagej.updater.util.StderrProgress;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.jar.*;

/** Maintainer tooling only. This class has no remote upload operation. */
public final class UpdateSiteTool {
    public static final String SITE="FilAdh", URL="https://sites.imagej.net/FilAdh/";
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String,String> PLATFORMS=Map.of(
        "pytorch-2.0.0-2.0.0-windows-x86_64-cpu-gpu","win64",
        "pytorch-2.0.0-2.0.0-linux-x86_64-cpu-gpu","linux64",
        "pytorch-2.0.0-2.0.0-linux-arm64-cpu","linux-arm64",
        "pytorch-2.0.0-2.0.0-macosx-arm64-cpu","macos-arm64");
    public static final class Entry {
        public String path,sha256,updaterChecksum,platform="";
        public long bytes,timestamp;
        public List<String> dependencies=new ArrayList<>();
    }
    public static final class Manifest {
        public String name=SITE,url=URL,uploadAccount="Guillermo_Rey",version="4.2.0";
        public List<Entry> files=new ArrayList<>();
        public List<String> suppliedByFiji=new ArrayList<>();
        public Map<String,String> platformValidation=Map.of("win64","Windows CPU smoke test required for each release","linux64","packaged, not runtime tested","linux-arm64","packaged, not runtime tested","macos-arm64","packaged, not runtime tested");
    }
    public static void main(String[] args)throws Exception{
        if(args.length==0)throw new IllegalArgumentException("stage <project> <release> <engines> <clean-Fiji-root> <new-output> <YYYYMMDDhhmmss> | install-test <manifest> <Fiji-root> <loopback-site-URL>");
        switch(args[0]){
            case "stage" -> stage(Path.of(args[1]),Path.of(args[2]),Path.of(args[3]),Path.of(args[4]),Path.of(args[5]),Long.parseLong(args[6]));
            case "install-test" -> install(Path.of(args[1]),Path.of(args[2]),args[3]);
            case "install-local" -> installLocal(Path.of(args[1]),Path.of(args[2]),Path.of(args[3]));
            default -> throw new IllegalArgumentException("Unknown command. This tool does not publish.");
        }
    }
    public static String sha256(Path file)throws Exception{
        MessageDigest digest=MessageDigest.getInstance("SHA-256");try(InputStream in=Files.newInputStream(file)){byte[] buffer=new byte[65536];for(int n;(n=in.read(buffer))!=-1;)digest.update(buffer,0,n);}return HexFormat.of().formatHex(digest.digest());
    }
    static Path inside(Path root,String relative)throws IOException{
        if(relative.contains("\\")||relative.startsWith("/")||relative.contains(":"))throw new IOException("Not a relative Fiji path: "+relative);
        Path resolved=root.toAbsolutePath().normalize().resolve(relative).normalize();
        if(!resolved.startsWith(root.toAbsolutePath().normalize()))throw new IOException("Path leaves Fiji root: "+relative);return resolved;
    }
    static String artifact(Path jar){return FileObject.getFilename(jar.getFileName().toString(),true);}
    static List<Path> jars(Path root)throws IOException{
        if(!Files.isDirectory(root))return List.of();try(var stream=Files.walk(root)){return stream.filter(p->p.toString().endsWith(".jar")).sorted().toList();}
    }
    public static void stage(Path project,Path release,Path engines,Path baseline,Path output,long timestamp)throws Exception{
        if(Files.exists(output))throw new IOException("Use a new output directory: "+output);
        // Parse the date as well as its width. Updater timestamps are not Unix seconds.
        LocalDateTime.parse(Long.toString(timestamp),java.time.format.DateTimeFormatter.ofPattern("uuuuMMddHHmmss"));
        Path compiled=project.resolve("target/FilAdh_Fiji.jar"),plugin=release.resolve("plugins/FilAdh_Fiji.jar");
        if(!sha256(compiled).equals(sha256(plugin)))throw new IOException("Release JAR differs from current Maven artifact. Refresh the release directory first.");
        List<Path> baselineJars=new ArrayList<>(jars(baseline.resolve("jars")));baselineJars.addAll(jars(baseline.resolve("plugins")));
        Map<String,List<Path>> byArtifact=new HashMap<>();for(Path jar:baselineJars)byArtifact.computeIfAbsent(artifact(jar),k->new ArrayList<>()).add(jar);
        Manifest manifest=new Manifest();Path payload=output.resolve("Fiji.app");Files.createDirectories(payload);
        add(manifest,payload,plugin,"plugins/FilAdh_Fiji.jar","",timestamp);
        List<String> core=new ArrayList<>();
        Path runtimeInputs=project.resolve("target/runtime-dependencies");
        if(!Files.isDirectory(runtimeInputs))throw new IOException("Build the plugin with Maven -Pupdate-site first (target/runtime-dependencies is required).");
        for(Path jar:jars(runtimeInputs)){
            List<Path> matches=byArtifact.getOrDefault(artifact(jar),List.of());
            if(matches.isEmpty()){add(manifest,payload,jar,"jars/"+jar.getFileName(),"",timestamp);continue;}
            Path same=matches.stream().filter(p->p.getFileName().equals(jar.getFileName())).findFirst().orElse(null);
            if(same==null){if(matches.size()!=1)throw new IOException("Ambiguous Fiji libraries for "+jar.getFileName()+": "+matches);same=matches.getFirst();System.out.println("FIJI_PROVIDED_VERSION_CHECK_REQUIRED "+jar.getFileName()+" -> "+same.getFileName());}
            else if(!UpdaterUtil.getJarDigest(same.toFile()).equals(UpdaterUtil.getJarDigest(jar.toFile())))throw new IOException("Same-name Fiji library differs semantically: "+same);
            String name=baseline.toAbsolutePath().normalize().relativize(same.toAbsolutePath().normalize()).toString().replace('\\','/');core.add(name);manifest.suppliedByFiji.add(name);
        }
        for(String id:List.of("ij.jar","imglib2.jar","bio-formats_plugins.jar")){
            List<Path> matches=byArtifact.getOrDefault(id,List.of());if(matches.size()!=1)throw new IOException("Expected one core dependency "+id+", got "+matches);
            String name=baseline.toAbsolutePath().normalize().relativize(matches.getFirst().toAbsolutePath().normalize()).toString().replace('\\','/');core.add(name);if(!manifest.suppliedByFiji.contains(name))manifest.suppliedByFiji.add(name);
        }
        // The existing lock contains the original scientific weights' SHA-256 values.
        var lock=JSON.fromJson(Files.readString(project.resolve("docs/developer/runtime-assets.json")),com.google.gson.JsonObject.class);
        for(var value:lock.getAsJsonArray("weights")){var item=value.getAsJsonObject();String file=item.get("file").getAsString();Path model=project.resolve("models/FilAdhExact").resolve(file);if(!sha256(model).equals(item.get("sha256").getAsString()))throw new IOException("Model checksum mismatch: "+file);add(manifest,payload,model,"models/FilAdhExact/"+file,"",timestamp);}
        for(String file:List.of("MODEL_MANIFEST.json","SHA256SUMS.txt"))add(manifest,payload,project.resolve("models/FilAdhExact/"+file),"models/FilAdhExact/"+file,"",timestamp);
        for(var platform:new TreeMap<>(PLATFORMS).entrySet()){
            Path folder=engines.resolve(platform.getKey());List<Path> components=jars(folder);if(components.isEmpty())throw new IOException("Missing supplied platform engine: "+folder);
            for(Path file:components)add(manifest,payload,file,"engines/"+platform.getKey()+"/"+file.getFileName(),platform.getValue(),timestamp);
        }
        Entry main=manifest.files.getFirst();main.dependencies.addAll(core);
        for(Entry entry:manifest.files)if(entry!=main)main.dependencies.add(entry.path);
        // Explicit resources and platform-tagged engine files are intentional: bytecode analysis cannot find them.
        writeSite(payload,output.resolve("site"),manifest);
        Files.writeString(output.resolve("manifest.json"),JSON.toJson(manifest)+"\n");
        Files.write(output.resolve("publish-files.txt"),manifest.files.stream().map(e->e.path).toList());
        Files.write(output.resolve("fiji-provided.txt"),manifest.suppliedByFiji);
        Files.writeString(output.resolve("SHA256SUMS.txt"),String.join("\n",manifest.files.stream().map(e->e.sha256+"  Fiji.app/"+e.path).toList())+"\n");
        System.out.println("STAGED "+manifest.files.size()+" files; "+manifest.suppliedByFiji.size()+" dependencies supplied by Fiji. No upload performed.");
    }
    static void add(Manifest manifest,Path payload,Path source,String path,String platform,long timestamp)throws Exception{
        Path dest=inside(payload,path);Files.createDirectories(dest.getParent());Files.copy(source,dest);
        Entry entry=new Entry();entry.path=path;entry.platform=platform;entry.timestamp=timestamp;entry.bytes=Files.size(dest);entry.sha256=sha256(dest);entry.updaterChecksum=UpdaterUtil.getDigest(path,dest.toFile());manifest.files.add(entry);
    }
    public static void writeSite(Path payload,Path site,Manifest manifest)throws Exception{
        Files.createDirectories(site);FilesCollection files=records(payload,manifest);
        for(Entry entry:manifest.files){Path dest=inside(site,entry.path+"-"+entry.timestamp);Files.createDirectories(dest.getParent());Files.copy(inside(payload,entry.path),dest,StandardCopyOption.REPLACE_EXISTING);}
        XMLFileWriter writer=new XMLFileWriter(files);writer.validate(false);Files.write(site.resolve("db.xml.gz"),writer.toCompressedByteArray(false));
    }
    public static FilesCollection records(Path payload,Manifest manifest)throws Exception{
        FilesCollection files=new FilesCollection(payload.toFile());files.addUpdateSite(SITE,URL,null,null,0);
        for(Entry entry:manifest.files){FileObject file=new FileObject(SITE,entry.path,entry.bytes,entry.updaterChecksum,entry.timestamp,FileObject.Status.INSTALLED);file.description="FilAdh 4.2.0 "+entry.path+(entry.path.equals("plugins/FilAdh_Fiji.jar")?"; requires Fiji Latest running Java 21 or later":"");if(!entry.platform.isEmpty())file.addPlatform(entry.platform);for(String dep:entry.dependencies)file.addDependency(dep,0,false);files.add(file);}
        return files;
    }
    public static Manifest read(Path file)throws IOException{return JSON.fromJson(Files.readString(file),Manifest.class);}
    /** Read-only loopback server and Updater in one process; no external server or credentials. */
    public static void installLocal(Path manifest,Path client,Path site)throws Exception{
        var server=com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",exchange->{try{Path file=inside(site,exchange.getRequestURI().getPath().substring(1));if(!Files.isRegularFile(file)){exchange.sendResponseHeaders(404,-1);return;}exchange.sendResponseHeaders(200,Files.size(file));try(var out=exchange.getResponseBody()){Files.copy(file,out);}}catch(IOException error){exchange.sendResponseHeaders(400,-1);}finally{exchange.close();}});
        server.start();try{install(manifest,client,"http://127.0.0.1:"+server.getAddress().getPort()+"/");}finally{server.stop(0);}
    }
    public static void install(Path manifestPath,Path client,String url)throws Exception{
        java.net.URI uri=java.net.URI.create(url);if(!Set.of("localhost","127.0.0.1","[::1]").contains(uri.getHost()))throw new IOException("Installation test accepts loopback URLs only.");
        Manifest manifest=read(manifestPath);FilesCollection files=new FilesCollection(client.toFile());files.read();
        // A no-JDK portable Fiji contains launchers for every OS. Specialize this installation test to its host.
        files.setActivePlatforms(files.platform());
        UpdateSite site=files.getUpdateSite(SITE,true);if(site==null)site=files.addUpdateSite(SITE,url,null,null,0);site.setURL(url);site.setActive(true);site.setTimestamp(0);
        XMLFileDownloader downloader=new XMLFileDownloader(files,List.of(SITE));downloader.start(true);if(!downloader.getWarnings().isEmpty())throw new IOException(downloader.getWarnings());
        Checksummer checksummer=new Checksummer(files,new StderrProgress());checksummer.updateFromLocal();
        List<String> selected=new ArrayList<>();for(Entry entry:manifest.files){FileObject file=files.get(entry.path);if(file==null)throw new IOException("Updater did not register "+entry.path);if(!file.isActivePlatform(files))continue;if(!Files.exists(inside(client,entry.path))||!entry.sha256.equals(sha256(inside(client,entry.path)))){file.setAction(files,Files.exists(inside(client,entry.path))?FileObject.Action.UPDATE:FileObject.Action.INSTALL);selected.add(entry.path);}}
        Installer installer=new Installer(files,new StderrProgress());installer.start();installer.moveUpdatedIntoPlace();
        // Rapid fixture updates can share the Updater cache's one-second mtime. Recheck downloaded files.
        if(checksummer.getCachedChecksums()!=null)for(String path:selected)checksummer.getCachedChecksums().remove(path);
        checksummer.updateFromLocal(selected);files.write();
        for(Entry entry:manifest.files){FileObject file=files.get(entry.path);if(!file.isActivePlatform(files))continue;Path local=inside(client,entry.path);if(!Files.exists(local)||!sha256(local).equals(entry.sha256))throw new IOException("Installed checksum mismatch: "+entry.path);}
        System.out.println("UPDATER_INSTALL_OK selected="+selected.size()+" platform="+files.platform());
    }
}
