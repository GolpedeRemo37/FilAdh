package org.filadh.fiji.v41;
import ij.*;import java.io.*;import java.nio.file.*;import java.util.*;import javax.swing.*;
import org.junit.jupiter.api.*;import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import static org.junit.jupiter.api.Assertions.*;
import org.filadh.fiji.FilAdhClassifierPlugin;import org.filadh.fiji.ui.ImageSelectionPanel;

@EnabledIfSystemProperty(named="filadh.sample",matches=".+")
class NativeWorkflowTest {
 @Test void thirdFrameBothChannelsAndClassifierLifecycle()throws Exception{
  Path root=Files.createDirectories(NativeStressTest.ROOT.resolve("real-T3"));
  ImagePlus source=IJ.openImage(System.getProperty("filadh.sample"));assertNotNull(source);assertEquals(5,source.getNFrames());assertEquals(4,source.getNChannels());
  RunConfig c=new RunConfig();c.image=source;c.output=root.resolve("segmentation").toFile();c.faChannel=3;c.sfChannel=2;c.allZ=c.allT=c.allSeries=false;c.t=3;c.z=1;c.review=false;
  File run=new BatchEngine(null,s->{}).run(c);File folder=new File(run,ResultPaths.stem(source.getTitle()));
  assertFalse(new File(folder,"Z1_T3").exists());assertTrue(new File(folder,"SF_classification.csv").isFile());
  OutputBundle.Entry saved=new OutputBundle.Entry(folder);assertTrue(saved.complete());assertTrue(saved.covers(1,1,3));assertFalse(saved.covers(1,1,1));
  ImagePlus sf=IJ.openImage(new File(folder,"SF_labels.tif").toString()),fa=IJ.openImage(new File(folder,"FA_labels.tif").toString());
  long faRows=Files.lines(new File(folder,"FA_measurements.csv").toPath()).skip(1).count(),sfRows=Files.lines(new File(folder,"SF_measurements.csv").toPath()).skip(1).count();
  assertTrue(faRows>0);assertTrue(sfRows>0);System.out.println("T3_OBJECTS FA="+faRows+" SF="+sfRows);
  ClassifierEngine.Input[] inputs={new ClassifierEngine.Input(new ImagePlus[]{source},null,2,""),new ClassifierEngine.Input(new ImagePlus[]{sf},null,1,""),new ClassifierEngine.Input(new ImagePlus[]{fa},null,1,"")};
  for(int n=0;n<2;n++){RunConfig options=new RunConfig();options.output=root.resolve("classifier").toFile();options.allZ=options.allT=options.allSeries=false;options.t=3;options.review=false;
   File out=new ClassifierEngine(null,s->{}).run(inputs,options);assertTrue(new File(out,"classifier_run_metadata.json").isFile());NativeStressTest.sample("classifier-real-T3-"+n);
  }
  // Test the classifier window's close path during an actual classification request.
  FilAdhClassifierPlugin plugin=new FilAdhClassifierPlugin();plugin.run("");NativeStressTest.edt(()->{});
  ImageSelectionPanel[] viewers=(ImageSelectionPanel[])NativeStressTest.field(plugin,"viewers");
  RunConfig options=(RunConfig)NativeStressTest.field(plugin,"options");options.output=root.resolve("classifier-close").toFile();options.review=false;
  NativeStressTest.edt(()->{try{viewers[0].setImage(source);viewers[1].setImage(sf);viewers[2].setImage(fa);viewers[0].setChannel(2);for(var v:viewers)v.setPlane(1,3);((JButton)NativeStressTest.field(plugin,"run")).doClick();}catch(Exception e){throw new RuntimeException(e);}});
  Process worker=NativeStressTest.nativeTask(NativeStressTest.field(plugin,"engine"));
  NativeStressTest.edt(()->{try{JFrame frame=(JFrame)NativeStressTest.field(plugin,"frame");frame.dispatchEvent(new java.awt.event.WindowEvent(frame,java.awt.event.WindowEvent.WINDOW_CLOSING));}catch(Exception e){throw new RuntimeException(e);}});
  NativeStressTest.idle(plugin);assertFalse(worker.isAlive());for(var v:viewers)assertNull(v.getImage());source.flush();sf.flush();fa.flush();NativeStressTest.sample("classifier-close-during-inference");
 }
}
