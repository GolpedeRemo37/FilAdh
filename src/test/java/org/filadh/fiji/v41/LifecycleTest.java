package org.filadh.fiji.v41;

import ij.*;
import ij.process.*;
import ij.io.Opener;
import java.io.File;
import java.nio.file.*;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.*;
import javax.swing.*;
import org.filadh.fiji.domain.PipelineResults;
import org.filadh.fiji.ui.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LifecycleTest {
    Path root;
    @BeforeEach void setup()throws Exception{root=Files.createTempDirectory(Files.createDirectories(Path.of("target/test-output")),"lifecycle-");}
    static ImagePlus raw(String title,int frames){
        ImageStack stack=new ImageStack(96,96);
        for(int t=1;t<=frames;t++)stack.addSlice(new ShortProcessor(96,96));
        ImagePlus image=new ImagePlus(title,stack);image.setDimensions(1,1,frames);
        image.getCalibration().setUnit("micron");image.getCalibration().pixelWidth=image.getCalibration().pixelHeight=.108;
        return image;
    }
    static PlaneResult plane(ReviewSession session,int t){
        RunConfig config=new RunConfig();config.faChannel=1;config.sfChannel=1;config.classify=false;config.allowSharedChannel=true;
        ImagePlus raw=BatchEngine.plane(session.source,1,1,t);
        ImagePlus label=new ImagePlus("labels",new ShortProcessor(96,96));
        for(int y=20;y<45;y++)for(int x=24;x<55;x++)label.getProcessor().set(x,y,1);
        label.setCalibration(raw.getCalibration().copy());
        PlaneResult result=new PlaneResult(config,session.source,1,t,session.folder,session.key());
        result.focal(new ScaleSpace(raw,config),new PipelineResults.Focal(label,null,null,null,null,null,null));
        result.filaments(new ScaleSpace(raw,config),new PipelineResults.Filaments(label,null,null,null,null,null,null));
        label.flush();raw.flush();session.add(result);return result;
    }
    @Test void singleCanonicalOutputAndCoordinates()throws Exception{
        ImagePlus raw=raw("Experiment.tif",3);ReviewSession session=new ReviewSession(raw,root.resolve("Experiment").toFile());
        OutputBundle.bind(session,"Experiment.tif",null,1,1,1);
        plane(session,1);plane(session,3);session.save();
        try(var paths=Files.walk(root)){assertEquals(0,paths.filter(p->p.getFileName().toString().matches("Z[0-9]+_T[0-9]+|ROIs.zip")).count());}
        ImagePlus saved=new Opener().openImage(new File(session.folder,"SF_labels.tif").toString());
        assertEquals(3,saved.getNFrames());assertEquals(0,saved.getStack().getProcessor(2).get(25,25));
        assertEquals(1,saved.getStack().getProcessor(3).get(25,25));
        String csv=Files.readString(session.folder.toPath().resolve("SF_measurements.csv"));
        assertTrue(csv.startsWith("Source_series,Z,T,"));assertTrue(csv.contains("1,1,3,"));
        OutputBundle.Entry entry=new OutputBundle.Entry(session.folder);assertTrue(entry.covers(1,1,3));assertFalse(entry.covers(1,1,2));
        session.close();saved.flush();raw.flush();assertEquals(0,ReviewSession.sessionCount());
    }
    @Test void reviewReplacementAndCloseReleaseMasksHistoryAndListeners()throws Exception{
        ImagePlus raw=raw("Repeated.tif",1);
        List<WeakReference<ReviewSession>> sessions=new ArrayList<>();
        List<WeakReference<ImagePlus>> images=new ArrayList<>();
        for(int n=0;n<20;n++){
            ReviewSession session=new ReviewSession(raw,root.resolve("run"+n).toFile());PlaneResult p=plane(session,1);
            sessions.add(new WeakReference<>(session));images.add(new WeakReference<>(p.sfLabels));
            SwingUtilities.invokeAndWait(session::open);
            assertEquals(1,ReviewSession.sessionCount());
            if(n%2==0){session.close();assertTrue(session.isDisposed());assertTrue(session.planes.isEmpty());assertFalse(session.editor.canUndo());assertEquals(0,ReviewSession.sessionCount());}
        }
        // Last replacement is intentionally left open; closing it cleans up the last global registration.
        ReviewSession last=sessions.getLast().get();assertNotNull(last);last.close();last=null;
        SwingUtilities.invokeAndWait(()->{});
        for(int i=0;i<8&&sessions.stream().anyMatch(r->r.get()!=null);i++){System.gc();Thread.sleep(60);SwingUtilities.invokeAndWait(()->{});}
        assertTrue(sessions.stream().allMatch(r->r.get()==null),"disposed sessions must be collectible");
        assertTrue(images.stream().allMatch(r->r.get()==null),"disposed mask ImagePlus objects must be collectible");
        raw.flush();
    }
    @Test void activeImageIsAnActionAndPreviewDisposes()throws Exception{
        ImageSelectionPanel viewer=new ImageSelectionPanel("Test",new LogPanel());ImagePlus raw=raw("Input.tif",1);
        Field f=ImageSelectionPanel.class.getDeclaredField("activeButton");f.setAccessible(true);JButton button=(JButton)f.get(viewer);
        SwingUtilities.invokeAndWait(()->{button.setSelected(true);viewer.setImage(raw);});
        assertFalse(button.isSelected());assertEquals(1,viewer.assignedChannel());
        SwingUtilities.invokeAndWait(viewer::dispose);assertNull(viewer.getImage());assertEquals(0,viewer.seriesImages().length);raw.flush();
    }
    @Test void invalidScopeRejectedBeforeInference(){
        RunConfig c=new RunConfig();c.tFrom=1;c.tTo=6;assertThrows(IllegalArgumentException.class,()->c.tBounds(5));
        c.tTo=5;assertArrayEquals(new int[]{1,5,1},c.tBounds(5));
    }
    @Test void repeatedCompositeExportsReleaseBorrowedStacksWithoutChangingInput()throws Exception{
        ImagePlus base=raw("Two channels",2);base.setDimensions(2,1,1);
        base.getStack().getProcessor(1).set(8,9,1234);base.getStack().getProcessor(2).set(8,9,4321);
        ImagePlus composite=new CompositeImage(base,CompositeImage.GRAYSCALE);
        for(int n=0;n<12;n++){
            AtomicFiles.tiff(composite,root.resolve("composite.tif").toFile());
            assertEquals(1234,composite.getStack().getProcessor(1).get(8,9));assertEquals(4321,composite.getStack().getProcessor(2).get(8,9));
        }
        ImagePlus saved=new Opener().openImage(root.resolve("composite.tif").toString());assertEquals(2,saved.getNChannels());assertEquals(4321,saved.getStack().getProcessor(2).get(8,9));saved.flush();composite.flush();base.flush();
    }
    @Test void closingClassificationReviewFlushesCorrectionsAndReleasesHistory()throws Exception{
        ImagePlus raw=raw("Class edits.tif",1);ReviewSession session=new ReviewSession(raw,root.resolve("classes").toFile());PlaneResult p=plane(session,1);
        p.classes=new int[]{0,1};p.classImage=new ImagePlus("Classes",new ByteProcessor(96,96));
        p.classTable=new org.filadh.fiji.results.MeasurementTable("Filament_ID","Class_ID","Class_Label","Class_Color");p.classTable.addRow(1,1,"Dorsal","cyan");p.rebuildClassImage();
        SwingUtilities.invokeAndWait(()->{session.open();session.editor.changeClass(p,1,2);assertTrue(session.editor.canUndo());assertTrue(session.editor.undo());assertEquals(1,p.classes[1]);assertTrue(session.editor.redo());assertEquals(2,p.classes[1]);});
        session.close();assertFalse(session.editor.canUndo());assertFalse(session.editor.canRedo());assertTrue(session.planes.isEmpty());assertNull(p.classImage);assertNull(p.sfLabels);
        assertTrue(Files.readString(session.folder.toPath().resolve("SF_classification.csv")).contains("Ventral"));
        assertEquals(0,ReviewSession.sessionCount());raw.flush();
    }
}
