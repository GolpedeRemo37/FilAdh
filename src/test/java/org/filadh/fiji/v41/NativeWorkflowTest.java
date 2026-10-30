package org.filadh.fiji.v41;
import ij.*;import ij.io.FileSaver;import ij.process.ShortProcessor;import java.io.*;import java.nio.file.*;import java.util.*;import javax.swing.*;
import org.junit.jupiter.api.*;import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import static org.junit.jupiter.api.Assertions.*;
import org.filadh.fiji.FilAdhClassifierPlugin;import org.filadh.fiji.ui.ImageSelectionPanel;

@EnabledIfSystemProperty(named="filadh.nativeTests",matches="true")
class NativeWorkflowTest {
 @Test void thirdFrameBothChannelsAndClassifierLifecycle()throws Exception{
  Path root=Files.createDirectories(NativeStressTest.ROOT.resolve("real-T3"));
  Path sample=Path.of(System.getProperty("filadh.sample",root.resolve("ci-input/STACK.tif").toString()));if(!Files.isRegularFile(sample))writeSyntheticSample(sample);
  ImagePlus source=IJ.openImage(sample.toString());assertNotNull(source);assertEquals(5,source.getNFrames());assertEquals(4,source.getNChannels());
  RunConfig c=new RunConfig();c.image=source;c.output=root.resolve("segmentation").toFile();c.faChannel=3;c.sfChannel=2;c.allZ=c.allT=c.allSeries=false;c.t=3;c.z=1;c.review=false;
  File run=new BatchEngine(null,s->{}).run(c);File folder=new File(run,ResultPaths.stem(source.getTitle()));
  assertFalse(new File(folder,"Z1_T3").exists());assertTrue(new File(folder,"SF_classification.csv").isFile());
  OutputBundle.Entry saved=new OutputBundle.Entry(folder);assertTrue(saved.complete());assertTrue(saved.covers(1,1,3));assertFalse(saved.covers(1,1,1));
  ImagePlus sf=IJ.openImage(new File(folder,"SF_labels.tif").toString()),fa=IJ.openImage(new File(folder,"FA_labels.tif").toString());
  long faRows=Files.lines(new File(folder,"FA_measurements.csv").toPath()).skip(1).count(),sfRows=Files.lines(new File(folder,"SF_measurements.csv").toPath()).skip(1).count();
  System.out.println("T3_OBJECTS FA="+faRows+" SF="+sfRows);
  ClassifierEngine.Input[] inputs={new ClassifierEngine.Input(new ImagePlus[]{source},null,2,""),new ClassifierEngine.Input(new ImagePlus[]{sf},null,1,""),new ClassifierEngine.Input(new ImagePlus[]{fa},null,1,"")};
  RunConfig classifierOptions=new RunConfig();classifierOptions.output=root.resolve("classifier").toFile();classifierOptions.allZ=classifierOptions.allT=classifierOptions.allSeries=false;classifierOptions.t=3;classifierOptions.review=false;
  File classifierOut=new ClassifierEngine(null,s->{}).run(inputs,classifierOptions);Path classifierMetadata=new File(classifierOut,"classifier_run_metadata.json").toPath();assertTrue(Files.isRegularFile(classifierMetadata));
  String classifierReport=Files.readString(classifierMetadata);assertTrue(classifierReport.contains("\"status\":\"completed\""));assertTrue(classifierReport.contains("\"planes_classified\":1"));NativeStressTest.sample("classifier-real-T3");
  // Test the classifier window's close path during an actual classification request.
  FilAdhClassifierPlugin plugin=new FilAdhClassifierPlugin();plugin.run("");NativeStressTest.edt(()->{});
  ImageSelectionPanel[] viewers=(ImageSelectionPanel[])NativeStressTest.field(plugin,"viewers");
  RunConfig options=(RunConfig)NativeStressTest.field(plugin,"options");options.output=root.resolve("classifier-close").toFile();options.review=false;
  NativeStressTest.edt(()->{try{viewers[0].setImage(source);viewers[1].setImage(sf);viewers[2].setImage(fa);viewers[0].setChannel(2);for(var v:viewers)v.setPlane(1,3);((JButton)NativeStressTest.field(plugin,"run")).doClick();}catch(Exception e){throw new RuntimeException(e);}});
  Process worker=NativeStressTest.nativeTask(NativeStressTest.field(plugin,"engine"));
  NativeStressTest.edt(()->{try{JFrame frame=(JFrame)NativeStressTest.field(plugin,"frame");frame.dispatchEvent(new java.awt.event.WindowEvent(frame,java.awt.event.WindowEvent.WINDOW_CLOSING));}catch(Exception e){throw new RuntimeException(e);}});
  NativeStressTest.idle(plugin);assertFalse(worker.isAlive());for(var v:viewers)assertNull(v.getImage());source.flush();sf.flush();fa.flush();NativeStressTest.sample("classifier-close-during-inference");
 }

 private static void writeSyntheticSample(Path path)throws IOException{
  Files.createDirectories(path.getParent());int w=512,h=512,frames=5;ImageStack stack=new ImageStack(w,h);
  for(int t=0;t<frames;t++)for(int c=0;c<4;c++){
   ShortProcessor plane=new ShortProcessor(w,h);
   for(int y=0;y<h;y++)for(int x=0;x<w;x++){
    int value=80+Math.floorMod(x*17+y*29+c*83+t*31,280);
    if(c==1){for(int line=0;line<12;line++){int y0=(line*41+x/3+t*5)%h;if(Math.abs(y-y0)<=1)value+=2600;}}
    if(c==2){for(int row=0;row<7;row++)for(int col=0;col<7;col++){int dx=x-(38+col*70+(t%2)*2),dy=y-(38+row*70+(t%2)*2);if(dx*dx/25+dy*dy/9<=1)value+=5200;}}
    plane.set(x,y,Math.min(65535,value));
   }
   stack.addSlice(plane);
  }
  ImagePlus image=new ImagePlus("STACK.tif",stack);image.setDimensions(4,1,frames);image.setOpenAsHyperStack(true);image.getCalibration().setUnit("micron");image.getCalibration().pixelWidth=.10833333604166673;image.getCalibration().pixelHeight=.10833333604166673;
  boolean saved=new FileSaver(image).saveAsTiffStack(path.toString());image.flush();if(!saved)throw new IOException("Could not write synthetic CI sample: "+path);
 }
}

