package org.filadh.fiji.v41;

import ij.*;
import ij.io.FileSaver;
import ij.process.ShortProcessor;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VirtualExportTest {
    Path root;

    @Test void repeatedExportsKeepVirtualSourcePixelsAndDimensions() throws Exception {
        root=Files.createTempDirectory(Files.createDirectories(Path.of("target/test-output")),"virtual-export-");
        for (int channels : new int[]{1,4}) for (int frames : new int[]{1,3}) {
            ImageStack pixels = new ImageStack(32,32);
            for (int n=1;n<=channels*frames;n++) {
                ShortProcessor plane = new ShortProcessor(32,32);
                plane.set(8,9,100+n);pixels.addSlice(plane);
            }
            ImagePlus original = new ImagePlus("source",pixels);
            original.setDimensions(channels,1,frames);
            Path input=root.resolve("input-"+channels+"-"+frames+".tif");
            assertTrue(frames*channels>1?new FileSaver(original).saveAsTiffStack(input.toString()):new FileSaver(original).saveAsTiff(input.toString()));
            ImagePlus loaded=BatchEngine.browse(input.toFile())[0];
            try {
                for(int repeat=0;repeat<3;repeat++) {
                    AtomicFiles.tiff(loaded,root.resolve("output.tif").toFile());
                    assertEquals(channels,loaded.getNChannels());assertEquals(frames,loaded.getNFrames());
                    for(int n=1;n<=channels*frames;n++) assertEquals(100+n,loaded.getStack().getProcessor(n).get(8,9));
                }
            } finally {loaded.close();original.flush();}
        }
    }

    @Test void completeBundleSaveRetainsVirtualInputForReviewAndRepeatedSave() throws Exception {
        Path folder=Files.createTempDirectory(Files.createDirectories(Path.of("target/test-output")),"virtual-bundle-");
        ImagePlus template=LifecycleTest.raw("actin",1);template.getProcessor().set(8,9,1234);
        Path input=folder.resolve("actin.tif");assertTrue(new FileSaver(template).saveAsTiff(input.toString()));template.flush();
        ImagePlus raw=BatchEngine.browse(input.toFile())[0];
        ReviewSession session=new ReviewSession(raw,folder.resolve("results").toFile(),false);
        try{
            OutputBundle.bind(session,"actin.tif",input.toFile(),1,1,1);
            LifecycleTest.plane(session,1);ReviewSession.enhanceDisplay(raw);
            for(int repeat=0;repeat<3;repeat++){
                session.save();assertEquals(1234,raw.getStack().getProcessor(1).get(8,9));
                for(String name:new String[]{"Original_with_ROIs.tif","Actin_image.tif","FA_labels.tif","SF_labels.tif"})
                    assertTrue(Files.isRegularFile(session.folder.toPath().resolve(name)),name);
            }
        } finally {session.close();raw.close();}
    }
}
