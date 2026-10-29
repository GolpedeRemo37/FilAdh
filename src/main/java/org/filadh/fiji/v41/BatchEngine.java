package org.filadh.fiji.v41;

import ij.*;
import ij.process.ImageProcessor;
import ij.measure.Calibration;
import loci.formats.ImageReader;
import loci.plugins.BF;
import loci.plugins.in.ImporterOptions;
import java.io.*;
import java.security.MessageDigest;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.SwingUtilities;
import org.filadh.fiji.domain.*;
import org.filadh.fiji.io.ResultSaver;
import org.filadh.fiji.processing.*;
import org.filadh.fiji.runtime.*;
import org.filadh.fiji.results.PhysicalCalibration;

/** Shared synchronous API for the UI, ImageJ macros and headless scripts. */
public final class BatchEngine {
    public interface Progress { void update(int done,int total,String stage); }
    private static final AtomicBoolean RUNNING=new AtomicBoolean();
    private static volatile BatchEngine current;
    private volatile boolean stop;
    private volatile JdllRunner activeRunner;
    private volatile boolean paused;
    private final Object pauseMonitor=new Object();
    private final Progress progress;
    private final PipelineLog logSink;
    private final StringBuilder jobs=new StringBuilder();
    private final StringBuilder log=new StringBuilder();
    private int expected,completed;
    private File runFolder;
    private String modelsJson="{}";
    private ReviewSession reviewAtEnd;
    public BatchEngine(Progress progress){this(progress,null);}
    public BatchEngine(Progress progress,PipelineLog sink){this.progress=progress;this.logSink=sink;}
    public static boolean isRunning(){return RUNNING.get();}
    public static void claimClassifier(){if(!RUNNING.compareAndSet(false,true))throw new IllegalStateException("Another FilAdh run is active.");}
    public static void releaseClassifier(){RUNNING.set(false);}
    public static boolean shouldReview(boolean requested,int sourceCount){return requested&&sourceCount==1&&!java.awt.GraphicsEnvironment.isHeadless()&&!ij.macro.Interpreter.isBatchMode();}
    public static void stopCurrent(){if(current!=null)current.requestStop();}
    public static String stopForMacro(){stopCurrent();return "Stop requested";}
    public static void pauseCurrent(){if(current!=null)current.requestPause();}
    public static void resumeCurrent(){if(current!=null)current.resume();}
    public static boolean isPaused(){return current!=null&&current.paused;}
    public void requestPause(){paused=true;writeLog("Pause requested; waiting for the current native stage.");}
    public void resume(){synchronized(pauseMonitor){paused=false;pauseMonitor.notifyAll();}writeLog("Resumed.");}
    public void requestStop(){synchronized(pauseMonitor){stop=true;paused=false;pauseMonitor.notifyAll();}JdllRunner runner=activeRunner;if(runner!=null)runner.cancel();}
    private void check(){
        synchronized(pauseMonitor){while(paused&&!stop){try{pauseMonitor.wait(150);}catch(InterruptedException e){Thread.currentThread().interrupt();stop=true;}}}
        if(stop)throw new Cancelled();
    }
    private void writeLog(String message){synchronized(log){log.append(message).append('\n');}if(logSink!=null)logSink.write(message);else IJ.log("[FilAdh] "+message);}
    private static final class Cancelled extends RuntimeException {}
    public File run(RunConfig c) {
        c.validate();
        if(!RUNNING.compareAndSet(false,true))throw new IllegalStateException("Another FilAdh run is active.");
        current=this;
        String status="failed",error=null;
        JdllRunner runner=null;
        try {
            runFolder=JobFolders.create(c.output);
            report(0,1,"Checking files and model integrity...");
            check();modelsJson=verifyModels();check();
            List<Plan> plans=plan(c);
            boolean reviewSingle=shouldReview(c.review,plans.size());
            if(c.review&&plans.size()>1)writeLog("Multiple independent images/positions: all results will be saved; automatic review is disabled for the complete batch.");
            if(plans.isEmpty())throw new IllegalArgumentException("No supported microscopy images found.");
            for(Plan p:plans)expected+=c.countZ(p.zEnd)*c.countT(p.tEnd);
            metadata("running",null,c);
            runner=new JdllRunner();activeRunner=runner;check();
            PipelineLog logger=this::writeLog;
            ResultPaths resultPaths=new ResultPaths();
            for(Plan p:plans) {
                check();
                if(reviewAtEnd!=null){reviewAtEnd.source.close();reviewAtEnd=null;}
                report(completed,expected,"Opening "+p.title+" - series "+(p.series+1));
                ImagePlus source=p.paired?openPair(p,c):p.image!=null?p.image:open(p);
                ReviewSession session=null;
                try {
                RunConfig job=c.forInput(p.file,p.image,p.series+1);
                if(p.paired){job.faChannel=1;job.sfChannel=2;job.allowSharedChannel=false;job.settings.useManualPixelSize=false;}
                validateChannels(source,job);
                PhysicalCalibration.require(source,job.settings);
                File folder=resultPaths.folder(runFolder,p.file==null?p.title:p.file.getAbsolutePath(),p.title,p.series+1,p.seriesCount);
                folder.mkdirs();
                session=new ReviewSession(source,folder);
                OutputBundle.bind(session,p.title,p.file,p.series+1,p.seriesCount,job.sfChannel>0?job.sfChannel:job.faChannel);
                try {
                for(int t=p.tStart;t<=p.tEnd;t+=p.tStep) for(int z=p.zStart;z<=p.zEnd;z+=p.zStep) {
                    if(!c.includesT(t)||!c.includesZ(z))continue;
                    check();
                    String coordinate=p.title+" / S"+(p.series+1)+" Z"+z+" T"+t;
                    PlaneResult result=new PlaneResult(job,source,z,t,folder,session.key());
                    PipelineResults.Focal fa=null;
                    PipelineResults.Filaments sf=null;
                    PipelineResults.Classification cl=null;
                    ScaleSpace faSpace=null,sfSpace=null;
                    try {
                        if(job.faChannel>0) {
                            report(completed,expected,coordinate+" - focal adhesions");
                            faSpace=new ScaleSpace(plane(source,job.faChannel,z,t),job);scaleLog(faSpace,logger,job);
                            fa=new FocalPipeline(runner,logger).run(faSpace.model,faSpace.modelSettings);check();
                            result.focal(faSpace,fa);
                        }
                        if(job.sfChannel>0) {
                            report(completed,expected,coordinate+" - actin filaments");
                            sfSpace=new ScaleSpace(plane(source,job.sfChannel,z,t),job);scaleLog(sfSpace,logger,job);
                            sf=new ActinPipeline(runner,logger).run(sfSpace.model,sfSpace.modelSettings);check();
                            result.filaments(sfSpace,sf);
                        }
                        if(job.classify) {
                            report(completed,expected,coordinate+" - fibre classes");
                            if(faSpace.model.getWidth()!=sfSpace.model.getWidth() || faSpace.model.getHeight()!=sfSpace.model.getHeight()) throw new IllegalArgumentException("FA and actin model grids disagree.");
                            cl=new FilamentClassifier(runner,logger).run(sf.labeledImage,fa.labeledImage,sfSpace.model,sfSpace.modelSettings);check();
                            result.classification(cl);
                        }
                        check();report(completed,expected,coordinate+" - saving");
                        session.add(result);result.faProb=null;result.sfProb=null;
                        if(jobs.length()>0)jobs.append(',');
                        jobs.append("{\"source\":").append(AtomicFiles.quote(p.title)).append(",\"series\":").append(p.series+1)
                            .append(",\"z\":").append(z).append(",\"t\":").append(t)
                            .append(",\"fa_count\":").append(result.faTable==null?0:result.faTable.size())
                            .append(",\"sf_count\":").append(result.sfTable==null?0:result.sfTable.size())
                            .append(",\"input_pixel_x_um\":").append(faSpace!=null?faSpace.sx:sfSpace.sx)
                            .append(",\"input_pixel_y_um\":").append(faSpace!=null?faSpace.sy:sfSpace.sy)
                            .append(",\"model_width\":").append(faSpace!=null?faSpace.model.getWidth():sfSpace.model.getWidth())
                            .append(",\"model_height\":").append(faSpace!=null?faSpace.model.getHeight():sfSpace.model.getHeight()).append('}');
                        completed++;metadata("running",null,c);
                    } finally {
                        ResultSaver.closeFocal(fa);ResultSaver.closeFilaments(sf);ResultSaver.closeClassification(cl);
                        if(faSpace!=null){faSpace.model.flush();faSpace.raw.flush();}
                        if(sfSpace!=null){sfSpace.model.flush();sfSpace.raw.flush();}
                        if(!session.planes.contains(result))result.close();
                    }
                }
                } finally {
                    // Completed planes keep their original image/ROI archive even after Stop/failure.
                    if(!session.planes.isEmpty()){
                        ReviewSession.enhanceDisplay(source);session.save();
                        if(reviewSingle&&!stop)reviewAtEnd=session;
                    }
                }
                } finally {
                    if(session!=null&&reviewAtEnd!=session)session.close();
                    if((session==null||reviewAtEnd!=session)&&(p.image==null||p.paired)){source.changes=false;source.close();source.flush();}
                }
                check();
            }
            status="completed";report(completed,expected,"Completed - "+completed+" planes saved");
            return runFolder;
        } catch(Cancelled | JdllRunner.Cancelled e) {
            status="stopped";report(completed,Math.max(expected,1),"Stopped - "+completed+" completed planes kept");
            reviewAtEnd=null;return runFolder;
        } catch(Throwable e) {
            if(stop){status="stopped";reviewAtEnd=null;report(completed,Math.max(expected,1),"Stopped - incomplete plane discarded");return runFolder;}
            error=e.toString();throw new IllegalStateException("FilAdh failed: "+e.getMessage()+ (runFolder==null?"":"\n"+(completed>0?"Completed planes retained in: ":"Error details saved in: ")+runFolder),e);
        } finally {
            try {
                if(runner!=null)runner.close();
                if(runFolder!=null){metadata(status,error,c);AtomicFiles.text(new File(runFolder,"run.log"),log.toString());}
                if(!stop&&"completed".equals(status))openReview();
                if(reviewAtEnd!=null&&(stop||!"completed".equals(status))){reviewAtEnd.close();reviewAtEnd=null;}
            } finally {activeRunner=null;current=null;RUNNING.set(false);}
        }
    }
    private void openReview() {
        if(reviewAtEnd==null||ij.macro.Interpreter.isBatchMode())return;
        try {
            final ReviewSession display=reviewAtEnd;
            if(SwingUtilities.isEventDispatchThread())display.open();else SwingUtilities.invokeAndWait(display::open);
            reviewAtEnd=null;
        } catch(Throwable e) {
            if(e instanceof InterruptedException)Thread.currentThread().interrupt();
            Throwable cause=e instanceof java.lang.reflect.InvocationTargetException?((java.lang.reflect.InvocationTargetException)e).getCause():e;
            StringWriter trace=new StringWriter();cause.printStackTrace(new PrintWriter(trace));
            writeLog("Results were saved, but review could not open: "+cause);
            if(runFolder!=null){AtomicFiles.text(new File(runFolder,"review_error.log"),trace.toString());AtomicFiles.text(new File(runFolder,"review_status.json"),"{\"status\":\"failed\",\"error\":"+AtomicFiles.quote(cause.toString())+"}");AtomicFiles.text(new File(runFolder,"run.log"),log.toString());}
            throw new IllegalStateException("Results saved. Could not open Fiji review: "+cause+". See review_error.log in "+runFolder,cause);
        }
    }
    private void report(int done,int total,String stage){writeLog(stage);IJ.showStatus("FilAdh: "+stage);IJ.showProgress(done,Math.max(1,total));if(progress!=null)progress.update(done,total,stage);}
    private void scaleLog(ScaleSpace s,PipelineLog logger,RunConfig c) {
        logger.write(String.format(Locale.ROOT,"Pixel size %.8g x %.8g um; input %dx%d -> model %dx%d; target %.8g um",s.sx,s.sy,s.raw.getWidth(),s.raw.getHeight(),s.model.getWidth(),s.model.getHeight(),c.targetPixel));
        if(s.sx>c.targetPixel*1.1 || s.sy>c.targetPixel*1.1)logger.write("NOTICE: coarser sampling than training; performance may degrade. No interpolation can recover missing detail.");
    }
    private void metadata(String status,String error,RunConfig c) {
        AtomicFiles.text(new File(runFolder,"run_metadata.json"),"{\n\"plugin_version\":\""+RunConfig.VERSION+"\",\n\"schema_version\":2,\n\"status\":"+AtomicFiles.quote(status)+",\n\"error\":"+AtomicFiles.quote(error)+",\n\"expected_jobs\":"+expected+",\n\"completed_job_records\":"+completed+",\n\"target_pixel_um\":"+c.targetPixel+",\n\"rescale_finer_images\":"+c.rescale+",\n\"fa_channel\":"+c.faChannel+",\n\"sf_channel\":"+c.sfChannel+",\n\"classify\":"+c.classify+",\n\"show_results\":"+c.review+",\n\"fa_threshold\":"+c.settings.faThreshold+",\n\"sf_threshold\":"+c.settings.sfThreshold+",\n\"sf_length_method\":\"calibrated major-axis projected extent on original grid\",\n\"label_upsampling\":\"nearest neighbour\",\n\"intensity_measurements\":\"raw original pixels; display contrast is non-destructive\",\n\"models\":"+modelsJson+",\n\"jobs\":["+jobs+"]\n}");
    }
    public static ImagePlus plane(ImagePlus source,int channel,int z,int t) {
        ImageProcessor ip=source.getStack().getProcessor(source.getStackIndex(channel,z,t)).duplicate();
        ImagePlus p=new ImagePlus(source.getTitle()+"_C"+channel+"_Z"+z+"_T"+t,ip);
        p.setCalibration(source.getCalibration().copy());
        for(String property:new String[]{"Info","FilAdh.PixelWidthMicron","FilAdh.PixelHeightMicron","FilAdh.FullImageWidthMicron","FilAdh.FullImageHeightMicron"}) {
            Object value=source.getProperty(property);if(value!=null)p.setProperty(property,value);
        }
        return p;
    }
    private static void validateChannels(ImagePlus image,RunConfig c) {
        if(c.faChannel>0&&c.faChannel==c.sfChannel&&image.getNChannels()!=1)throw new IllegalArgumentException("Shared analysis channels are allowed only for single-channel images: "+image.getTitle());
        if(Math.max(c.faChannel,c.sfChannel)>image.getNChannels())throw new IllegalArgumentException(image.getTitle()+" has "+image.getNChannels()+" channels; requested FA="+c.faChannel+", actin="+c.sfChannel);
    }
    private static final class Plan {
        File file;ImagePlus image;String title;File sfFile;ImagePlus sfImage;boolean paired;int series,seriesCount,zStart,zEnd,tStart,tEnd,zStep=1,tStep=1;
    }
    private List<Plan> plan(RunConfig c)throws Exception {
        if(c.separateInputs())return pairedPlan(c);
        List<Plan> plans=new ArrayList<Plan>();
        if(c.input==null&&c.files==null) {
            Plan p=new Plan();p.image=c.image;p.title=c.image.getTitle();p.series=0;p.seriesCount=1;
            c.seriesBounds(1);int[] zb=c.zBounds(c.image.getNSlices()),tb=c.tBounds(c.image.getNFrames());p.zStart=zb[0];p.zEnd=zb[1];p.zStep=zb[2];p.tStart=tb[0];p.tEnd=tb[1];p.tStep=tb[2];
            if(p.zStart<1 || p.zEnd>c.image.getNSlices() || p.tStart<1 || p.tEnd>c.image.getNFrames())throw new IllegalArgumentException("Z/time selection outside image dimensions");
            validateChannels(c.image,c);plans.add(p);return plans;
        }
        File[] files=c.files!=null?c.files.clone():c.input.isDirectory()?c.input.listFiles(f->f.isFile() && supported(f)):new File[]{c.input};
        if(files==null)throw new IOException("Cannot read input folder");
        if(c.files==null)Arrays.sort(files,Comparator.comparing(File::getName));
        for(File file:files) {
            check();
            try(ImageReader reader=new ImageReader()) {
                reader.setId(file.getAbsolutePath());
                int count=reader.getSeriesCount();
                int[] sb=c.seriesBounds(count);int first=sb[0]-1,last=sb[1]-1;
                if(first<0 || last>=count)throw new IllegalArgumentException("Series "+c.series+" does not exist in "+file);
                for(int s=first;s<=last;s+=sb[2]) {
                    if(!c.includesSeries(s+1))continue;
                    reader.setSeries(s);
                    if(c.faChannel>0&&c.faChannel==c.sfChannel&&reader.getSizeC()!=1)throw new IllegalArgumentException("Shared analysis channels require a single-channel image: "+file.getName());
                    if(Math.max(c.faChannel,c.sfChannel)>reader.getSizeC())throw new IllegalArgumentException(file.getName()+" series "+(s+1)+" has only "+reader.getSizeC()+" channels");
                    Plan p=new Plan();p.file=file;p.title=file.getName();p.series=s;p.seriesCount=count;
                    int[] zb=c.zBounds(reader.getSizeZ()),tb=c.tBounds(reader.getSizeT());p.zStart=zb[0];p.zEnd=zb[1];p.zStep=zb[2];p.tStart=tb[0];p.tEnd=tb[1];p.tStep=tb[2];
                    if(p.zStart<1 || p.zEnd>reader.getSizeZ() || p.tStart<1 || p.tEnd>reader.getSizeT())throw new IllegalArgumentException("Z/time selection outside dimensions of "+file);
                    plans.add(p);
                }
            }
        }
        return plans;
    }
    private List<Plan> pairedPlan(RunConfig c)throws Exception{
        List<Plan> result=new ArrayList<Plan>();
        List<SegmentationSources.Pair> pairs=c.faFiles==null?null:SegmentationSources.pairs(Arrays.asList(c.faFiles),Arrays.asList(c.sfFiles));
        int count=pairs==null?1:pairs.size();
        for(int index=0;index<count;index++){check();SegmentationSources.Pair pair=pairs==null?null:pairs.get(index);ImagePlus[] fa=pair==null?c.faImages:browse(pair.fa),sf=null;
            try{sf=pair==null?c.sfImages:browse(pair.sf);if(fa==null||sf==null||fa.length==0||fa.length!=sf.length)throw new IllegalArgumentException("Both inputs must have the same number of positions.");int[] sb=c.seriesBounds(fa.length);
                for(int s=sb[0];s<=sb[1];s+=sb[2]){if(!c.includesSeries(s))continue;check();if(pair!=null&&pair.fa.getCanonicalFile().equals(pair.sf.getCanonicalFile())&&fa[s-1].getNChannels()>1&&c.faChannel==c.sfChannel)throw new IllegalArgumentException("The same multichannel input cannot supply the same channel to both analyses. Share the input and choose different channels.");RunConfig fc=c.forInput(pair==null?null:pair.fa,fa[s-1],s),sc=c.forInput(pair==null?null:pair.sf,sf[s-1],s);SegmentationSources.validate(fa[s-1],sf[s-1],c.faChannel,c.sfChannel,fc,sc);
                    int[] zb=c.zBounds(fa[s-1].getNSlices()),tb=c.tBounds(fa[s-1].getNFrames());Plan p=new Plan();p.paired=true;p.title=pair==null?ResultPaths.stem(sf[s-1].getTitle()):pair.key;p.file=pair==null?null:pair.fa;p.sfFile=pair==null?null:pair.sf;p.image=pair==null?fa[s-1]:null;p.sfImage=pair==null?sf[s-1]:null;p.series=s-1;p.seriesCount=fa.length;p.zStart=zb[0];p.zEnd=zb[1];p.zStep=zb[2];p.tStart=tb[0];p.tEnd=tb[1];p.tStep=tb[2];result.add(p);
                }
            }finally{if(pair!=null){for(ImagePlus image:fa)image.close();if(sf!=null)for(ImagePlus image:sf)image.close();}}
        }return result;
    }
    private ImagePlus openPair(Plan p,RunConfig c)throws Exception{
        ImagePlus[] fa=p.file==null?new ImagePlus[]{p.image}:browse(p.file),sf=null;
        try{sf=p.sfFile==null?new ImagePlus[]{p.sfImage}:browse(p.sfFile);ImagePlus f=fa[p.file==null?0:p.series],s=sf[p.sfFile==null?0:p.series];SegmentationSources.validate(f,s,c.faChannel,c.sfChannel,c.forInput(p.file,f,p.series+1),c.forInput(p.sfFile,s,p.series+1));check();ImagePlus merged=SegmentationSources.merge(f,s,c.faChannel,c.sfChannel,p.title);merged.setProperty("FilAdh.FaSource",p.file==null?f.getTitle():p.file.getAbsolutePath());merged.setProperty("FilAdh.SfSource",p.sfFile==null?s.getTitle():p.sfFile.getAbsolutePath());merged.setProp("FilAdh.FaInputChannel",Integer.toString(c.faChannel));merged.setProp("FilAdh.SfInputChannel",Integer.toString(c.sfChannel));return merged;}
        finally{if(p.file!=null)for(ImagePlus image:fa)image.close();if(p.sfFile!=null&&sf!=null)for(ImagePlus image:sf)image.close();}
    }
    public static ImagePlus[] browse(File file)throws Exception {
        ImporterOptions options=new ImporterOptions();options.setId(file.getAbsolutePath());options.setOpenAllSeries(true);options.setVirtual(true);
        options.setQuiet(true);options.setColorMode(ImporterOptions.COLOR_MODE_GRAYSCALE);options.setStackOrder("XYCZT");
        return BF.openImagePlus(options);
    }
    private static ImagePlus open(Plan p)throws Exception {
        ImporterOptions o=new ImporterOptions();o.setId(p.file.getAbsolutePath());o.setOpenAllSeries(false);
        for(int i=0;i<p.seriesCount;i++)o.setSeriesOn(i,i==p.series);
        o.setQuiet(true);o.setColorMode(ImporterOptions.COLOR_MODE_GRAYSCALE);o.setStackOrder("XYCZT");
        ImagePlus[] result=BF.openImagePlus(o);
        if(result.length!=1)throw new IllegalStateException("Expected one source series, got "+result.length);
        result[0].setTitle(p.title+" [S"+(p.series+1)+"]");return result[0];
    }
    public static boolean supported(File f) {
        String s=f.getName().toLowerCase(Locale.ROOT);
        return s.endsWith(".tif")||s.endsWith(".tiff")||s.endsWith(".nd2")||s.endsWith(".lif")||s.endsWith(".czi")||s.endsWith(".lsm")||s.endsWith(".oir")||s.endsWith(".oib")||s.endsWith(".vsi")||s.endsWith(".ims");
    }
    static String verifyModels()throws Exception {
        String[] names={"fa_enhancement_jdll.pt","fa_segmentation_jdll.pt","sf_mask_tangent_jdll.pt","filament_classifier_jdll.pt"};
        String[] hashes={"e5d21dd37b09702395e8aab62dead656c8bf36ca62112f81db2a9ec98cefd20b","c71222910385a4add9d74b531e7cba22056885dd2cafc312cd920a69bfa22007","bce87060cf57898de04b2ec0a751970fd93278a83f5f4efd0bfed60cf9f6568a","b9899c230fe7d3f616760d9aea582b5d9fe1890bf40db15f177fa476f4f652e6"};
        StringBuilder json=new StringBuilder("{");
        for(int i=0;i<names.length;i++) {
            File f=ModelPaths.require(names[i],"FilAdh 4.1 integrity check");MessageDigest digest=MessageDigest.getInstance("SHA-256");
            try(InputStream in=Files.newInputStream(f.toPath())){byte[] b=new byte[65536];int n;while((n=in.read(b))>0)digest.update(b,0,n);}
            StringBuilder hex=new StringBuilder();for(byte b:digest.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
            if(!hex.toString().equals(hashes[i]))throw new IllegalStateException("Model SHA-256 mismatch: "+f);
            if(i>0)json.append(',');json.append(AtomicFiles.quote(names[i])).append(':').append(AtomicFiles.quote(hex.toString()));
        }
        return json.append('}').toString();
    }
}
