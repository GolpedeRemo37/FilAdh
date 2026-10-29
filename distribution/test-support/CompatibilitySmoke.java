import ij.*;
import ij.process.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import javax.swing.SwingUtilities;
import io.bioimage.modelrunner.tensor.Tensor;
import org.filadh.fiji.domain.PipelineResults;
import org.filadh.fiji.results.MeasurementTable;
import org.filadh.fiji.runtime.*;
import org.filadh.fiji.v41.*;

/** Installed-Fiji compatibility probe. Uses synthetic fixtures, not private acquisitions. */
public final class CompatibilitySmoke {
    private static final int W=128,H=128;
    private static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        Path fiji=Path.of(args[0]).toAbsolutePath(),output=Path.of(args[1]).toAbsolutePath();
        System.setProperty("ij.dir",fiji.toString());System.setProperty("plugins.dir",fiji.toString());System.setProperty("filadh.layoutTest","true");
        require(Runtime.version().feature()==21,"Compatibility baseline requires Java 21");
        new ImageJ(ImageJ.NO_SHOW);
        try {
            Map commands=Menus.getCommands();
            require(commands!=null&&String.valueOf(commands.get("FilAdh")).contains("org.filadh.fiji.FilAdhPlugin")&&String.valueOf(commands.get("FilAdh Classifier")).contains("org.filadh.fiji.FilAdhClassifierPlugin"),"Both Fiji menu commands must register");
            require(Path.of(org.filadh.fiji.FilAdhPlugin.class.getProtectionDomain().getCodeSource().getLocation().toURI()).equals(fiji.resolve("plugins/FilAdh_Fiji.jar")),"Plugin must load from the tested Fiji, not the Maven classpath");
            System.out.println("INSTALLED_MENU_AND_CLASSPATH_OK");
            forwardAllModels(fiji,Path.of(args[2]));
            ImagePlus raw=fixture();ImagePlus sf=labels(false),fa=labels(true);
            try {
                RunConfig run=config(output.resolve("segmentation"));run.image=raw;run.faChannel=1;run.sfChannel=2;run.classify=true;
                File segmented=new BatchEngine(null,System.out::println).run(run);
                require(Files.readString(segmented.toPath().resolve("run_metadata.json")).contains("\"status\":\"completed\""),"Segmentation did not finish");
                Path bundle=segmented.toPath().resolve("Compatibility_fixture");
                checkBundle(bundle);
                System.out.println("FILADH_NATIVE_PIPELINE_OK");
                ClassifierEngine.Input[] inputs={new ClassifierEngine.Input(new ImagePlus[]{raw},null,2,""),new ClassifierEngine.Input(new ImagePlus[]{sf},null,1,""),new ClassifierEngine.Input(new ImagePlus[]{fa},null,1,"")};
                for(int repeat=0;repeat<2;repeat++){
                    File classified=new ClassifierEngine(null,System.out::println).run(inputs,config(output.resolve("classifier")));
                    require(Files.readString(classified.toPath().resolve("classifier_run_metadata.json")).contains("\"status\":\"completed\""),"Classifier did not finish");
                    Path result=classified.toPath().resolve("Compatibility_fixture");checkBundle(result);
                    try(var lines=Files.lines(result.resolve("SF_classification.csv"))){require(lines.skip(1).filter(s->!s.isBlank()).count()==2,"Classifier must retain two synthetic filament IDs");}
                    require(raw.getNFrames()==3&&raw.getNSlices()==2&&raw.getStack().getProcessor(raw.getStackIndex(2,2,3)).get(30,30)>0,"Save must retain source dimensions and pixels");
                }
                System.out.println("CLASSIFIER_REPEATED_SAVE_OK");
                review(raw,fa,sf,output.resolve("review"));
                BatchEngine stopped=new BatchEngine(null,System.out::println);stopped.requestStop();RunConfig cancellation=config(output.resolve("cancelled"));cancellation.image=raw;cancellation.faChannel=1;cancellation.sfChannel=2;
                File cancelled=stopped.run(cancellation);require(Files.readString(cancelled.toPath().resolve("run_metadata.json")).contains("\"status\":\"stopped\""),"Pre-inference cancellation did not stop");require(!BatchEngine.isRunning(),"Processing lock not released");
                System.out.println("PRE_INFERENCE_STOP_AND_LOCK_OK");
            } finally {raw.close();raw.flush();sf.close();sf.flush();fa.close();fa.flush();}
            SwingUtilities.invokeAndWait(()->{});Thread.sleep(300);
            require(ProcessHandle.current().descendants().noneMatch(ProcessHandle::isAlive),"Native worker survived compatibility run");
            Files.writeString(output.resolve("PASS.txt"),"Both plugins, four models, native processing, repeated exports, review/Undo/Redo and pre-inference Stop passed.\n");
            System.out.println("COMPATIBILITY_SMOKE_OK");
        } finally {SwingUtilities.invokeAndWait(()->{for(java.awt.Window window:java.awt.Window.getWindows())window.dispose();});}
        System.exit(0);
    }
    private static RunConfig config(Path output){RunConfig c=new RunConfig();c.output=output.toFile();c.review=false;c.allZ=c.allT=c.allSeries=false;c.z=2;c.t=3;c.series=1;return c;}
    private static void forwardAllModels(Path fiji,Path lock)throws Exception{
        String[] names={"fa_enhancement_jdll.pt","fa_segmentation_jdll.pt","sf_mask_tangent_jdll.pt","filament_classifier_jdll.pt"};int[] in={1,2,1,3},out={1,1,3,4};
        Map<String,String> hashes=new HashMap<>();for(String line:Files.readAllLines(lock))if(!line.isBlank()){String[] fields=line.trim().split("\\s+",2);hashes.put(fields[1],fields[0]);}
        for(String name:names){Path model=ModelPaths.require(name,"Compatibility check").toPath().toAbsolutePath();require(model.startsWith(fiji.resolve("models/FilAdhExact")),"Model loaded from outside Fiji");var digest=java.security.MessageDigest.getInstance("SHA-256");try(var input=Files.newInputStream(model)){byte[] buffer=new byte[65536];for(int count;(count=input.read(buffer))!=-1;)digest.update(buffer,0,count);}require(java.util.HexFormat.of().formatHex(digest.digest()).equals(hashes.get(name)),"Unexpected model bytes: "+name);System.out.println("MODEL_SHA256_OK "+name);}
        try(JdllRunner runner=new JdllRunner()){
            for(int m=0;m<names.length;m++){
                Path model=ModelPaths.require(names[m],"Compatibility check").toPath().toAbsolutePath();require(model.startsWith(fiji.resolve("models/FilAdhExact")),"Model loaded from outside Fiji");
                float[][] pixels=new float[in[m]][W*H];for(int c=0;c<pixels.length;c++)for(int n=0;n<W*H;n++)pixels[c][n]=(n%31)/31f;
                Tensor input=null,result=null;
                try {input=runner.buildTensor("compatibility",pixels,W,H);result=runner.run(names[m],"Compatibility",input,out[m],W,H);for(int c=0;c<out[m];c++)for(float v:runner.channel(result,c,W,H,W,H))require(Float.isFinite(v),"Nonfinite model output");}
                finally {JdllRunner.safeClose(result);JdllRunner.safeClose(input);}
                System.out.println("MODEL_FORWARD_OK "+names[m]);
            }
        }
    }
    private static ImagePlus fixture(){
        ImageStack stack=new ImageStack(W,H);
        for(int t=1;t<=3;t++)for(int z=1;z<=2;z++)for(int c=1;c<=2;c++){
            ShortProcessor ip=new ShortProcessor(W,H);for(int y=0;y<H;y++)for(int x=0;x<W;x++){
                int value=200+(x*17+y*31+t*7+z*11)%101;
                if(c==1&&((x-30)*(x-30)+(y-30)*(y-30)<36||(x-90)*(x-90)+(y-90)*(y-90)<36))value=30000;
                if(c==2&&(Math.abs(y-x)<3||Math.abs(y-(H-x))<3))value=30000;
                ip.set(x,y,value);
            }stack.addSlice(ip);
        }
        ImagePlus raw=new ImagePlus("Compatibility_fixture.tif",stack);raw.setDimensions(2,2,3);raw.setOpenAsHyperStack(true);calibrate(raw);return raw;
    }
    private static ImagePlus labels(boolean adhesion){
        ImageStack stack=new ImageStack(W,H);
        for(int t=1;t<=3;t++)for(int z=1;z<=2;z++){
            ShortProcessor ip=new ShortProcessor(W,H);
            for(int id=1;id<=2;id++){int y=30+(id-1)*60;for(int yy=y-2;yy<=y+2;yy++)for(int x=adhesion?28:20;x<=(adhesion?32:100);x++)ip.set(x,yy,id);}
            stack.addSlice(ip);
        }
        ImagePlus image=new ImagePlus(adhesion?"FA object masks":"SF object masks",stack);image.setDimensions(1,2,3);calibrate(image);return image;
    }
    private static void calibrate(ImagePlus image){image.getCalibration().setUnit("micron");image.getCalibration().pixelWidth=image.getCalibration().pixelHeight=.108;}
    private static void checkBundle(Path folder)throws Exception{
        for(String name:List.of("Original_with_ROIs.tif","Actin_image.tif","FA_labels.tif","SF_labels.tif","SF_classes.tif","FA_measurements.csv","SF_measurements.csv","SF_classification.csv","All_ROIs.zip","filadh-inputs.properties"))require(Files.isRegularFile(folder.resolve(name)),"Missing output "+folder.resolve(name));
        for(String name:List.of("FA_labels.tif","SF_labels.tif","SF_classes.tif")){ImagePlus image=IJ.openImage(folder.resolve(name).toString());try{require(image!=null&&image.getWidth()==W&&image.getHeight()==H&&image.getNSlices()==2&&image.getNFrames()==3,"Saved TIFF lost its grid: "+name);}finally{if(image!=null){image.close();image.flush();}}}
        try(ZipFile zip=new ZipFile(folder.resolve("All_ROIs.zip").toFile())){for(var entries=zip.entries();entries.hasMoreElements();)require(entries.nextElement().getName().endsWith(".roi"),"Invalid ROI ZIP entry");}
    }
    private static void review(ImagePlus raw,ImagePlus fa,ImagePlus sf,Path root)throws Exception{
        for(int repeat=0;repeat<2;repeat++){
            ReviewSession session=new ReviewSession(raw,root.resolve("session-"+repeat).toFile(),false);
            ImagePlus plane=BatchEngine.plane(raw,2,2,3),faPlane=BatchEngine.plane(fa,1,2,3),sfPlane=BatchEngine.plane(sf,1,2,3);
            RunConfig c=config(root);c.rescale=false;c.faChannel=1;c.sfChannel=2;ScaleSpace space=new ScaleSpace(plane,c);
            try {
                PlaneResult p=new PlaneResult(c,raw,2,3,session.folder,session.key());p.focal(space,new PipelineResults.Focal(faPlane,null,null,null,null,null,null));p.filaments(space,new PipelineResults.Filaments(sfPlane,null,null,null,null,null,null));
                p.classes=new int[]{0,1,2};p.classImage=new ImagePlus("Classes",new ByteProcessor(W,H));p.classImage.setCalibration(raw.getCalibration().copy());
                p.classTable=new MeasurementTable("Filament_ID","Class_ID","Class_Label","Class_Color");p.classTable.addRow(1,1,"Dorsal","cyan");p.classTable.addRow(2,2,"Ventral","magenta");p.rebuildClassImage();session.add(p);
                SwingUtilities.invokeAndWait(()->{session.open();session.editor.changeClass(p,1,2);require(p.classes[1]==2,"Class edit failed");require(session.editor.undo()&&p.classes[1]==1,"Undo failed");require(session.editor.redo()&&p.classes[1]==2,"Redo failed");session.save();});
            } finally {session.close();plane.flush();faPlane.flush();sfPlane.flush();space.model.flush();}
            require(ReviewSession.sessionCount()==0,"Review not released");require(raw.getStack().getProcessor(raw.getStackIndex(2,2,3)).get(30,30)>0,"Closing review damaged source pixels");
        }
        System.out.println("REVIEW_SAVE_UNDO_REDO_CLOSE_OK");
    }
}
