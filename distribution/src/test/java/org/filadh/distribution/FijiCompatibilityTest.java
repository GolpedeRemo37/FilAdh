package org.filadh.distribution;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import net.imagej.updater.*;

class FijiCompatibilityTest {
    UpdaterRoundTripTest fixture;
    @BeforeEach void setup()throws Exception{
        fixture=new UpdaterRoundTripTest();fixture.setup();
        FilesCollection clean=new FilesCollection(fixture.client.toFile());clean.read();
        for(var site:clean.getUpdateSites(true))site.setActive(false);
        clean.write();
    }
    @AfterEach void stop(){fixture.stop();}
    @Test void publicationMustContainPluginModelsAndBackend()throws Exception{
        FilesCollection empty=new FilesCollection(fixture.client.toFile());
        assertThrows(FijiCompatibility.NotPublished.class,()->FijiCompatibility.requirePublication(empty));
        var manifest=manifest();FilesCollection records=UpdateSiteTool.records(fixture.payload,manifest);
        assertDoesNotThrow(()->FijiCompatibility.requirePublication(records));
        records.remove(records.get("engines/test/engine.jar"));
        assertThrows(java.io.IOException.class,()->FijiCompatibility.requirePublication(records));
    }
    @Test void onlyReadOnlyPublicSiteOrLoopbackCanBeUsed()throws Exception{
        assertEquals("https",FijiCompatibility.allowedSite(UpdateSiteTool.URL).getScheme());
        assertEquals("127.0.0.1",FijiCompatibility.allowedSite("http://127.0.0.1:1234/").getHost());
        assertThrows(java.io.IOException.class,()->FijiCompatibility.allowedSite("https://example.org/"));
        assertThrows(java.io.IOException.class,()->FijiCompatibility.allowedSite("http://user:password@127.0.0.1:1234/"));
    }
    @Test void publicInstallerAndAssetFetcherWorkAgainstLoopbackPublication()throws Exception{
        var manifest=manifest();UpdateSiteTool.writeSite(fixture.payload,fixture.site,manifest);
        String url="http://127.0.0.1:"+fixture.server.getAddress().getPort()+"/";
        FijiCompatibility.installPublished(fixture.client,url);
        for(var entry:manifest.files)assertEquals(entry.sha256,UpdateSiteTool.sha256(fixture.client.resolve(entry.path)));
        Path assets=fixture.root.resolve("downloaded-assets");FijiCompatibility.fetchAssets(assets,url);
        assertFalse(Files.exists(assets.resolve("plugins/FilAdh_Fiji.jar")));
        assertEquals(manifest.files.get(1).sha256,UpdateSiteTool.sha256(assets.resolve(manifest.files.get(1).path)));
        assertTrue(Files.isRegularFile(assets.resolve("downloaded-assets.json")));
    }
    @Test void assetFetcherRejectsTamperedBytes()throws Exception{
        var manifest=manifest();UpdateSiteTool.writeSite(fixture.payload,fixture.site,manifest);
        var model=manifest.files.get(1);
        Files.writeString(fixture.site.resolve(model.path+"-"+model.timestamp),"tampered fixture");
        String url="http://127.0.0.1:"+fixture.server.getAddress().getPort()+"/";
        var error=assertThrows(java.io.IOException.class,()->FijiCompatibility.fetchAssets(fixture.root.resolve("tampered-download"),url));
        assertTrue(error.getMessage().contains("checksum mismatch"));
    }
    private UpdateSiteTool.Manifest manifest()throws Exception{
        var result=new UpdateSiteTool.Manifest();long timestamp=20261029000000L;
        result.files.add(fixture.entry("plugins/FilAdh_Fiji.jar","plugin fixture","",timestamp));
        for(int i=0;i<4;i++)result.files.add(fixture.entry("models/FilAdhExact/model-"+i+".pt","fixture, not trained weights "+i,"",timestamp));
        result.files.add(fixture.entry("engines/test/engine.jar","backend fixture","",timestamp));
        return result;
    }
}
