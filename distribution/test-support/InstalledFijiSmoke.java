import ij.*;
import ij.process.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import javax.swing.*;
import org.filadh.fiji.runtime.*;
import org.filadh.fiji.v41.*;
import io.bioimage.modelrunner.tensor.Tensor;

/** Installation smoke test, not an accuracy benchmark. Runs against installed Fiji libraries. */
public class InstalledFijiSmoke {
    public static void main(String[] args)throws Exception{
        Path fiji=Path.of(args[0]).toAbsolutePath();
        System.setProperty("ij.dir",fiji.toString());System.setProperty("plugins.dir",fiji.toString());System.setProperty("filadh.layoutTest","true");
        ImageJ app=new ImageJ(ImageJ.NO_SHOW);
        try{
            Map commands=Menus.getCommands();
            if(commands==null||!String.valueOf(commands.get("FilAdh")).contains("org.filadh.fiji.FilAdhPlugin")||!String.valueOf(commands.get("FilAdh Classifier")).contains("org.filadh.fiji.FilAdhClassifierPlugin"))throw new AssertionError("Fiji menu registration failed: plugins="+Menus.getPlugInsPath()+"; FilAdh="+(commands==null?null:commands.get("FilAdh"))+"; Classifier="+(commands==null?null:commands.get("FilAdh Classifier")));
            System.out.println("BOTH_FIJI_COMMANDS_REGISTERED");
            String[] models={"fa_enhancement_jdll.pt","fa_segmentation_jdll.pt","sf_mask_tangent_jdll.pt","filament_classifier_jdll.pt"};
            int[] channels={1,2,1,3},outputs={1,1,3,4};int width=128,height=128;
            try(JdllRunner runner=new JdllRunner()){
                for(int model=0;model<models.length;model++){
                    Path file=ModelPaths.require(models[model],"Installation check").toPath().toAbsolutePath();
                    if(!file.startsWith(fiji.resolve("models/FilAdhExact")))throw new AssertionError("Model resolved outside installed Fiji: "+file);
                    float[][] pixels=new float[channels[model]][width*height];for(int c=0;c<pixels.length;c++)for(int i=0;i<pixels[c].length;i++)pixels[c][i]=(i%31)/31f;
                    Tensor input=null,result=null;
                    try{input=runner.buildTensor("installation_input",pixels,width,height);result=runner.run(models[model],"Installation check",input,outputs[model],width,height);float[] values=runner.channel(result,0,width,height,width,height);if(values.length!=width*height)throw new AssertionError("Wrong shape");for(float value:values)if(!Float.isFinite(value))throw new AssertionError("Nonfinite output");System.out.println("MODEL_LOAD_AND_FORWARD_OK "+models[model]);}
                    finally{JdllRunner.safeClose(result);JdllRunner.safeClose(input);}
                }
            }
            ImagePlus original=IJ.openImage(args[1]);if(original==null)throw new AssertionError("Example did not open");
            ImageStack stack=new ImageStack(width,height);
            for(int channel:new int[]{3,2}){ImageProcessor ip=original.getStack().getProcessor(original.getStackIndex(channel,1,3)).duplicate();ip.setRoi(Math.min(600,ip.getWidth()-width),Math.min(600,ip.getHeight()-height),width,height);stack.addSlice(ip.crop());}
            ImagePlus image=new ImagePlus("Installed_Fiji_smoke.tif",stack);image.setDimensions(2,1,1);image.setCalibration(original.getCalibration().copy());original.close();original.flush();
            RunConfig config=new RunConfig();config.image=image;config.faChannel=1;config.sfChannel=2;config.review=false;config.classify=true;config.allZ=config.allT=config.allSeries=false;config.output=Path.of(args[2]).toFile();
            File out=new BatchEngine(null,s->System.out.println("PIPELINE "+s)).run(config);
            if(!out.getName().matches("Work_[0-9]{8}(_[0-9]{2,})?"))throw new AssertionError("Unexpected job folder: "+out);
            Path result=out.toPath().resolve("Installed_Fiji_smoke");for(String name:List.of("FA_labels.tif","SF_labels.tif","SF_classes.tif","FA_measurements.csv","SF_measurements.csv","SF_classification.csv","filadh-inputs.properties"))if(!Files.isRegularFile(result.resolve(name)))throw new AssertionError("Missing output "+name);
            image.close();image.flush();SwingUtilities.invokeAndWait(()->{});Thread.sleep(300);
            if(ProcessHandle.current().descendants().anyMatch(ProcessHandle::isAlive))throw new AssertionError("Native worker survived smoke test");
            System.out.println("INSTALLED_FIJI_SMOKE_OK "+out);
        }finally{SwingUtilities.invokeAndWait(()->{for(java.awt.Window window:java.awt.Window.getWindows())window.dispose();});}
        System.exit(0);
    }
}
