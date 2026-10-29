package org.filadh.distribution;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.net.*;
import com.sun.net.httpserver.HttpServer;
import java.util.*;
import net.imagej.updater.*;

class UpdaterRoundTripTest {
    Path root,payload,site,client;
    HttpServer server;
    @BeforeEach void setup()throws Exception{
        root=Files.createTempDirectory(Files.createDirectories(Path.of("target/test-work")),"updater-");payload=Files.createDirectories(root.resolve("payload"));site=Files.createDirectories(root.resolve("site"));client=Files.createDirectories(root.resolve("client"));
        new FilesCollection(client.toFile()).write();
        server=HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(),0),0);
        server.createContext("/",exchange->{Path file=site.resolve(exchange.getRequestURI().getPath().substring(1)).normalize();if(!file.startsWith(site)||!Files.isRegularFile(file)){exchange.sendResponseHeaders(404,-1);exchange.close();return;}exchange.sendResponseHeaders(200,Files.size(file));try(var out=exchange.getResponseBody()){Files.copy(file,out);}});server.start();
    }
    @AfterEach void stop(){if(server!=null)server.stop(0);}
    UpdateSiteTool.Entry entry(String path,String text,String platform,long timestamp)throws Exception{
        Path file=UpdateSiteTool.inside(payload,path);Files.createDirectories(file.getParent());
        if(path.endsWith(".jar")){try(var jar=new java.util.jar.JarOutputStream(Files.newOutputStream(file))){jar.putNextEntry(new java.util.jar.JarEntry("fixture.txt"));jar.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));jar.closeEntry();}}else Files.writeString(file,text);
        var entry=new UpdateSiteTool.Entry();entry.path=path;entry.timestamp=timestamp;entry.bytes=Files.size(file);entry.sha256=UpdateSiteTool.sha256(file);entry.updaterChecksum=net.imagej.updater.util.UpdaterUtil.getDigest(path,file.toFile());entry.platform=platform;return entry;
    }
    @Test void arbitraryPtAndEngineLocationsInstallUpdateAndRespectPlatform()throws Exception{
        var manifest=new UpdateSiteTool.Manifest();
        manifest.files.add(entry("models/FilAdhExact/fixture.pt","test fixture, not trained weights: v1","",20261028000000L));
        manifest.files.add(entry("engines/linux-only/native.bin","linux fixture","linux64",20261028000000L));
        manifest.files.add(entry("engines/windows-only/native.bin","windows fixture","win64",20261028000000L));
        UpdateSiteTool.writeSite(payload,site,manifest);Path json=root.resolve("manifest.json");writeManifest(json,manifest);
        String url="http://localhost:"+server.getAddress().getPort()+"/";
        UpdateSiteTool.install(json,client,url);
        assertTrue(Files.exists(client.resolve("models/FilAdhExact/fixture.pt")));
        String active=new FilesCollection(client.toFile()).platform();
        assertEquals(active.equals("win64"),Files.exists(client.resolve("engines/windows-only/native.bin")));
        assertEquals(active.equals("linux64"),Files.exists(client.resolve("engines/linux-only/native.bin")));
        manifest.files.set(0,entry("models/FilAdhExact/fixture.pt","test fixture, not trained weights: v2","",20261028000001L));
        UpdateSiteTool.writeSite(payload,site,manifest);writeManifest(json,manifest);UpdateSiteTool.install(json,client,url);
        assertEquals("test fixture, not trained weights: v2",Files.readString(client.resolve("models/FilAdhExact/fixture.pt")));
        FilesCollection registered=new FilesCollection(client.toFile());registered.read();
        new Checksummer(registered,null).updateFromLocal();
        assertEquals(FileObject.Status.INSTALLED,registered.get("models/FilAdhExact/fixture.pt").getStatus());
    }
    @Test void generatedModelsAndPlatformDependenciesAreExplicit()throws Exception{
        var manifest=new UpdateSiteTool.Manifest();var plugin=entry("plugins/FilAdh_Fiji.jar","fixture","",20261028000000L);plugin.dependencies.add("models/FilAdhExact/fixture.pt");manifest.files.add(plugin);manifest.files.add(entry("models/FilAdhExact/fixture.pt","fixture","",20261028000000L));
        FilesCollection records=UpdateSiteTool.records(payload,manifest);assertTrue(records.get(plugin.path).hasDependency("models/FilAdhExact/fixture.pt"));
        assertThrows(java.io.IOException.class,()->UpdateSiteTool.inside(payload,"../outside.pt"));
        assertThrows(java.io.IOException.class,()->UpdateSiteTool.install(root.resolve("missing.json"),client,"https://sites.imagej.net/FilAdh/"));
        assertThrows(IllegalArgumentException.class,()->PublishUpdateSite.main(new String[0]));
        PublishUpdateSite.apply(records,manifest);assertTrue(records.get(plugin.path).hasDependency("models/FilAdhExact/fixture.pt"));
    }
    @Test void platformProjectionUsesOnlyTheMatchingEngine()throws Exception{
        var manifest=new UpdateSiteTool.Manifest();
        for(String platform:List.of("win64","linux64","linux-arm64","macos-arm64"))manifest.files.add(entry("engines/"+platform+"/engine.bin",platform,platform,20261028000000L));
        FilesCollection records=UpdateSiteTool.records(payload,manifest);
        for(String platform:List.of("win64","linux64","linux-arm64","macos-arm64")){records.setActivePlatforms(platform);int count=0;for(var file:records)if(file.isActivePlatform(records)){count++;assertEquals(Set.of(platform),new HashSet<>(file.getPlatforms()));}assertEquals(1,count);}
    }
    static void writeManifest(Path file,UpdateSiteTool.Manifest manifest)throws Exception{Files.writeString(file,new com.google.gson.Gson().toJson(manifest));}
}
