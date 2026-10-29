package org.filadh.fiji.v41;

import ij.*;
import ij.io.FileSaver;
import ij.process.ShortProcessor;
import java.io.File;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import javax.swing.*;
import org.filadh.fiji.FilAdhPlugin;
import org.filadh.fiji.ui.ImageSelectionPanel;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class FilAdhInputTest {
    FilAdhPlugin plugin;
    Path root;
    List<ImagePlus> borrowed=new ArrayList<>();
    @BeforeEach void start() throws Exception {
        root=Files.createTempDirectory(Files.createDirectories(Path.of("target/test-output")),"input-sharing-");
        plugin=new FilAdhPlugin();plugin.run("");SwingUtilities.invokeAndWait(()->{});
    }
    @AfterEach void close() throws Exception {SwingUtilities.invokeAndWait(()->invoke("closeWindow",new Class<?>[0]));for(ImagePlus image:borrowed)image.flush();}
    Object field(String name){try{Field f=FilAdhPlugin.class.getDeclaredField(name);f.setAccessible(true);return f.get(plugin);}catch(Exception e){throw new RuntimeException(e);}}
    Object invoke(String name,Class<?>[] types,Object... args){try{Method m=FilAdhPlugin.class.getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(plugin,args);}catch(Exception e){throw new RuntimeException(e);}}
    ImageSelectionPanel viewer(int role){return (ImageSelectionPanel)field(role==0?"faViewer":"sfViewer");}
    File input(String name,int channels,int frames){
        ImageStack stack=new ImageStack(32,32);for(int n=0;n<channels*frames;n++)stack.addSlice(new ShortProcessor(32,32));
        ImagePlus image=new ImagePlus(name,stack);image.setDimensions(channels,1,frames);
        image.getCalibration().setUnit("micron");image.getCalibration().pixelWidth=image.getCalibration().pixelHeight=.108;
        File file=root.resolve(name+".tif").toFile();assertTrue(stack.size()>1?new FileSaver(image).saveAsTiffStack(file.toString()):new FileSaver(image).saveAsTiff(file.toString()));image.flush();return file;
    }
    void load(int role,File file) throws Exception {
        SwingUtilities.invokeAndWait(()->invoke("openRole",new Class<?>[]{int.class,List.class},role,List.of(file)));
        long deadline=System.nanoTime()+30_000_000_000L;
        while((Boolean)field("loading")&&System.nanoTime()<deadline){Thread.sleep(25);SwingUtilities.invokeAndWait(()->{});}
        assertFalse((Boolean)field("loading"),"import must finish");
        assertNotNull(viewer(role).getImage());
    }
    @Test void multichannelImportReplacesStalePreviewAndRunsAsOneSource() throws Exception {
        load(0,input("old",1,1));File stack=input("new-stack",4,5);load(1,stack);
        SwingUtilities.invokeAndWait(()->{
            assertSame(viewer(0).getImage(),viewer(1).getImage());
            assertEquals(5,viewer(0).getImage().getNFrames());assertEquals(4,viewer(1).getImage().getNChannels());
            assertNotEquals(viewer(0).assignedChannel(),viewer(1).assignedChannel());
            RunConfig config=(RunConfig)invoke("config",new Class<?>[0]);
            assertFalse(config.separateInputs());assertEquals(stack.getAbsoluteFile(),config.files[0].getAbsoluteFile());
            assertTrue(((JButton)field("run")).isEnabled());
        });
    }
    @Test void separateSingleChannelInputsRemainIndependent() throws Exception {
        load(0,input("sample_GFP",1,3));load(1,input("sample_RFP",1,3));
        SwingUtilities.invokeAndWait(()->{
            assertNotSame(viewer(0).getImage(),viewer(1).getImage());
            RunConfig config=(RunConfig)invoke("config",new Class<?>[0]);assertTrue(config.separateInputs());
            assertTrue(((JButton)field("run")).isEnabled());
        });
    }
    @Test void replacingAnActiveMultichannelImageAlsoSharesIt() throws Exception {
        load(0,input("old_GFP",1,1));load(1,input("old_RFP",1,1));
        ImagePlus active=IJ.createHyperStack("Active acquisition",32,32,4,1,5,16);
        borrowed.add(active);
        SwingUtilities.invokeAndWait(()->{
            invoke("clearRole",new Class<?>[]{int.class},0);viewer(0).setImage(active);
            assertSame(active,viewer(1).getImage());
            RunConfig config=(RunConfig)invoke("config",new Class<?>[0]);assertFalse(config.separateInputs());assertSame(active,config.image);
        });
    }
}
