package org.filadh.fiji.v41;

import ij.*;
import ij.process.*;
import java.io.*;
import java.util.*;
import javax.swing.SwingUtilities;
import org.filadh.fiji.processing.*;
import org.filadh.fiji.domain.*;
import org.filadh.fiji.runtime.*;
import org.filadh.fiji.io.ResultSaver;
import org.filadh.fiji.results.PhysicalCalibration;

/** Classifies existing labels; folder matching is explicit, bijective and checked before inference. */
public final class ClassifierEngine {
    public interface MissingCoverageHandler {boolean proceed(List<OutputBundle.MissingPlane> planes)throws Exception;}
    public static final class Input {
        public ImagePlus[] images;
        public File folder;
        public File[] files;
        public int channel;
        public String suffix="";
        public Input(ImagePlus[] images,File folder,int channel,String suffix){this.images=images;this.folder=folder;this.channel=channel;this.suffix=suffix==null?"":suffix;}
    }
    public static final class Pair {
        public final String key;
        public final File[] files;
        Pair(String key,File...files){this.key=key;this.files=files;}
    }
    public static List<Pair> pairs(Input[] inputs){return ClassifierPairing.pairs(inputs);}
    private final BatchEngine.Progress progress;
    private final PipelineLog sink;
    private final MissingCoverageHandler missingHandler;
    private final StringBuilder log=new StringBuilder();
    private volatile boolean stopped,paused;
    private volatile JdllRunner activeRunner;
    private ReviewSession reviewAtEnd;
    public ClassifierEngine(BatchEngine.Progress progress,PipelineLog sink){this(progress,sink,null);}
    public ClassifierEngine(BatchEngine.Progress progress,PipelineLog sink,MissingCoverageHandler handler){this.progress=progress;this.sink=sink;this.missingHandler=handler;}
    public synchronized void pause(){paused=true;}
    public synchronized void resume(){paused=false;notifyAll();}
    public synchronized void stop(){stopped=true;paused=false;notifyAll();JdllRunner runner=activeRunner;if(runner!=null)runner.cancel();}
    public boolean isPaused(){return paused;}
    private synchronized void check(){while(paused&&!stopped)try{wait(150);}catch(InterruptedException e){Thread.currentThread().interrupt();stopped=true;}if(stopped)throw new Cancelled();}
    private static final class Cancelled extends RuntimeException{}
    private void report(int done,int total,String message){log.append(message).append('\n');if(sink!=null)sink.write(message);if(progress!=null)progress.update(done,total,message);}
    private static ImagePlus[][] load(Pair pair)throws Exception{ImagePlus[][] loaded=new ImagePlus[3][];try{for(int i=0;i<3;i++)loaded[i]=BatchEngine.browse(pair.files[i]);return loaded;}catch(Exception e){close(loaded);throw e;}}
    private static void close(ImagePlus[][] images){for(ImagePlus[] list:images)if(list!=null)for(ImagePlus image:list)image.close();}
    private static String roleName(int role){return role==0?"Actin image":role==1?"Filament mask":"Focal adhesion mask";}
    private static int positions(ImagePlus[][] inputs,RunConfig c){int count=inputs[0].length;if(count==0)throw new IllegalArgumentException("The actin input has no positions (S).");for(int i=1;i<3;i++)if(inputs[i].length!=count&&!(inputs[i].length==1&&c.countSeries(count)==1))throw new IllegalArgumentException("Position S: actin image has "+count+" positions; "+roleName(i)+" has "+inputs[i].length+". If a mask has one position, choose exactly one S in Analysis settings.");return count;}
    private static ImagePlus atSeries(ImagePlus[] images,int series){return images[images.length==1?0:series-1];}
    private static int maskZ(ImagePlus image,int z){return image.getNSlices()==1?1:z;}
    private static int maskT(ImagePlus image,int t){return image.getNFrames()==1?1:t;}
    public static void validate(ImagePlus[] images,Input[] inputs,RunConfig c){validate(images,inputs,c,null,null);}
    private static void validate(ImagePlus[] images,Input[] inputs,RunConfig c,OutputBundle.Entry sfEntry,OutputBundle.Entry faEntry){
        ImagePlus raw=images[0];PhysicalCalibration.require(raw,c.settings);
        for(int i=0;i<3;i++){
            ImagePlus image=images[i];int ch=inputs[i].channel;
            if(ch<1||ch>image.getNChannels())throw new IllegalArgumentException(roleName(i)+" ("+image.getTitle()+"): C"+ch+" is unavailable; choose C1..C"+image.getNChannels()+".");
            if(image.getWidth()!=raw.getWidth()||image.getHeight()!=raw.getHeight())throw new IllegalArgumentException(roleName(i)+" ("+image.getTitle()+"): X/Y is "+image.getWidth()+"×"+image.getHeight()+"; the actin image is "+raw.getWidth()+"×"+raw.getHeight()+".");
            if(i>0&&image.getNSlices()!=raw.getNSlices()&&!(image.getNSlices()==1&&c.countZ(raw.getNSlices())==1))throw new IllegalArgumentException(roleName(i)+" ("+image.getTitle()+"): Z has "+image.getNSlices()+" slice(s), actin has "+raw.getNSlices()+". If the mask has one slice, select exactly one Z in Analysis settings.");
            if(i>0&&image.getNFrames()!=raw.getNFrames()&&!(image.getNFrames()==1&&c.countT(raw.getNFrames())==1))throw new IllegalArgumentException(roleName(i)+" ("+image.getTitle()+"): T has "+image.getNFrames()+" frame(s), actin has "+raw.getNFrames()+". If the mask has one frame, select exactly one T in Analysis settings.");
            if(i>0){String unit=image.getCalibration().getUnit();if(!"pixel".equals(unit)&&!"pixels".equals(unit)){PhysicalCalibration a=PhysicalCalibration.require(raw,c.settings),b=PhysicalCalibration.require(image);if(Math.abs(a.pixelWidthMicron-b.pixelWidthMicron)>a.pixelWidthMicron*.001||Math.abs(a.pixelHeightMicron-b.pixelHeightMicron)>a.pixelHeightMicron*.001)throw new IllegalArgumentException(roleName(i)+" ("+image.getTitle()+") has a different pixel size from the actin image.");}}
        }
        for(int i=0;i<3;i++)for(int j=i+1;j<3;j++)if(images[i]==images[j]&&inputs[i].channel==inputs[j].channel)throw new IllegalArgumentException("Raw actin and the two label inputs must use distinct channels when sharing an image.");
        int[] zb=c.zBounds(raw.getNSlices()),tb=c.tBounds(raw.getNFrames());
        for(int t=tb[0];t<=tb[1];t+=tb[2])for(int z=zb[0];z<=zb[1];z+=zb[2])if(c.includesT(t)&&c.includesZ(z))for(int i=1;i<3;i++){OutputBundle.Entry entry=i==1?sfEntry:faEntry;if(entry!=null&&!entry.covers(i,z,t))continue;LabelInputs.read(images[i].getStack().getProcessor(images[i].getStackIndex(inputs[i].channel,maskZ(images[i],z),maskT(images[i],t))),i==1?"Filament labels":"Focal adhesion labels");}
    }
    public File run(Input[] inputs,RunConfig c)throws Exception{
        BatchEngine.claimClassifier();File output=null;String status="failed",error=null;int done=0,total=0,sources=0,missingCompleted=0;List<OutputBundle.MissingPlane> missingPlanes=new ArrayList<OutputBundle.MissingPlane>();boolean acceptedMissing=false;
        try{
            if(c.output==null)throw new IllegalArgumentException("Choose where to save results.");
            if(inputs==null||inputs.length!=3)throw new IllegalArgumentException("Three inputs are required.");
            for(Input input:inputs)if(input==null||input.channel<1||input.files==null&&input.folder==null&&(input.images==null||input.images.length==0))throw new IllegalArgumentException("Choose each image and its channel explicitly.");
            boolean folders=inputs[0].files!=null||inputs[0].folder!=null;for(Input input:inputs)if((input.files!=null||input.folder!=null)!=folders)throw new IllegalArgumentException("For a collection, open saved images or folders in all three viewers. Unsaved Fiji images can be used for one set at a time.");
            List<Pair> pairs=folders?pairs(inputs):Collections.singletonList(new Pair("Image"));
            BatchEngine.verifyModels();
            // Validate every pair/position and label plane before running a native model or saving outputs.
            for(Pair pair:pairs){check();if(pair.files.length==3)for(int a=0;a<3;a++)for(int b=a+1;b<3;b++)if(pair.files[a].getAbsoluteFile().equals(pair.files[b].getAbsoluteFile())&&inputs[a].channel==inputs[b].channel)throw new IllegalArgumentException("Choose different channels when the same file supplies more than one input.");report(0,Math.max(1,total),"Checking "+pair.key);ImagePlus[][] loaded=folders?load(pair):new ImagePlus[][]{inputs[0].images,inputs[1].images,inputs[2].images};try{int count=positions(loaded,c);int[] sb=c.seriesBounds(count);sources+=c.countSeries(count);for(int s=sb[0];s<=sb[1];s+=sb[2]){if(!c.includesSeries(s))continue;ImagePlus[] images={atSeries(loaded[0],s),atSeries(loaded[1],s),atSeries(loaded[2],s)};RunConfig checked=c.forInput(sourceFile(pair,images[0]),images[0],s);validate(images,inputs,checked,pair.files.length==3?OutputBundle.forFile(pair.files[1]):null,pair.files.length==3?OutputBundle.forFile(pair.files[2]):null);if(pair.files.length==3){OutputBundle.Entry entry=OutputBundle.forFile(pair.files[0]);int originalSeries=entry==null?s:entry.series();String name=entry==null?pair.files[0].getName():entry.props.getProperty("source_name",pair.key);missingPlanes.addAll(OutputBundle.missingCoverage(pair.files,checked,images[0].getNSlices(),images[0].getNFrames(),originalSeries,inputs[0].channel,inputs[1].channel,inputs[2].channel,name));}total+=c.countZ(images[0].getNSlices())*c.countT(images[0].getNFrames());}}finally{if(folders)close(loaded);}}
            if(!missingPlanes.isEmpty()){
                check();if(!c.allowMissingSegmentation&&missingHandler==null)throw new IllegalArgumentException("Some selected planes have no saved segmentation. Run interactively to confirm, or explicitly set allow_missing_segmentation=true for a scripted run. First: "+missingPlanes.get(0).description());
                boolean proceed=c.allowMissingSegmentation||missingHandler.proceed(Collections.unmodifiableList(missingPlanes));check();
                if(!proceed){status="cancelled";report(0,total,"Cancelled: missing segmentation was not accepted.");return null;}
                acceptedMissing=true;for(OutputBundle.MissingPlane gap:missingPlanes)report(0,total,"Missing segmentation; black classification placeholder: "+gap.description());
            }
            output=JobFolders.create(c.output);
            boolean show=BatchEngine.shouldReview(c.review,sources);
            if(c.review&&sources>1)report(0,total,"Multiple independent images/positions: saving all results without automatic review.");
            ResultPaths resultPaths=new ResultPaths();
            try(JdllRunner runner=new JdllRunner()){activeRunner=runner;check();
                for(Pair pair:pairs){check();ImagePlus[][] loaded=folders?load(pair):new ImagePlus[][]{inputs[0].images,inputs[1].images,inputs[2].images};
                    try{int[] sb=c.seriesBounds(positions(loaded,c));for(int s=sb[0];s<=sb[1];s+=sb[2]){
                        if(!c.includesSeries(s))continue;ImagePlus raw=atSeries(loaded[0],s);ImagePlus faMask=atSeries(loaded[2],s);boolean sameSource=faMask==raw||pair.files.length==3&&pair.files[0].getCanonicalFile().equals(pair.files[2].getCanonicalFile());RunConfig job=c.forInput(sourceFile(pair,raw),raw,s);job.sfChannel=inputs[0].channel;job.faChannel=sameSource?inputs[2].channel:0;job.classify=true;
                        OutputBundle.Entry saved=pair.files.length==3?OutputBundle.forFile(pair.files[0]):null;
                        String name=saved==null?(pair.files.length==3?pair.files[0].getName():raw.getTitle()):saved.props.getProperty("source_name");
                        int sourceSeries=saved==null?s:saved.series(),sourceCount=saved==null?loaded[0].length:saved.seriesCount();
                        String identity=saved==null?(pair.files.length==3?pair.files[0].getAbsolutePath():pair.key):(sourceCount>1?saved.folder.getParentFile():saved.folder).getAbsolutePath();
                        ReviewSession session=new ReviewSession(raw,resultPaths.folder(output,identity,name,sourceSeries,sourceCount),false);session.folder.mkdirs();
                        OutputBundle.bind(session,name,sourceFile(pair,raw),sourceSeries,sourceCount,inputs[0].channel);
                        OutputBundle.Entry sfEntry=pair.files.length==3?OutputBundle.forFile(pair.files[1]):null,faEntry=pair.files.length==3?OutputBundle.forFile(pair.files[2]):null;
                        int[] zb=c.zBounds(raw.getNSlices()),tb=c.tBounds(raw.getNFrames());
                        try{for(int t=tb[0];t<=tb[1];t+=tb[2])for(int z=zb[0];z<=zb[1];z+=zb[2]){
                            if(!c.includesT(t)||!c.includesZ(z))continue;
                            boolean missingSf=sfEntry!=null&&!sfEntry.covers(1,z,t),missingFa=faEntry!=null&&!faEntry.covers(2,z,t),missing=missingSf||missingFa;
                            check();report(done,total,pair.key+" / S"+sourceSeries+" Z"+z+" T"+t+(missing?" - black placeholder (segmentation missing)":" - classifying existing labels"));
                            ImagePlus plane=BatchEngine.plane(raw,inputs[0].channel,z,t);
                            ImagePlus sfMask=atSeries(loaded[1],s);
                            ImagePlus sl=missingSf?new ImagePlus("SF labels - not segmented",new ShortProcessor(raw.getWidth(),raw.getHeight())):LabelInputs.read(BatchEngine.plane(sfMask,inputs[1].channel,maskZ(sfMask,z),maskT(sfMask,t)).getProcessor(),"Filament labels").labelImage("SF labels");
                            ImagePlus fl=missingFa?new ImagePlus("FA labels - not segmented",new ShortProcessor(raw.getWidth(),raw.getHeight())):LabelInputs.read(BatchEngine.plane(faMask,inputs[2].channel,maskZ(faMask,z),maskT(faMask,t)).getProcessor(),"FA labels").labelImage("FA labels");
                            sl.setCalibration(plane.getCalibration().copy());fl.setCalibration(plane.getCalibration().copy());ImagePlus sm=null,fm=null;PipelineResults.Classification classification=null;
                            try{if(!missing){ScaleSpace space=new ScaleSpace(plane,job);sm=resize(sl,space.model);fm=resize(fl,space.model);ensureIds(sl,sm);ensureIds(fl,fm);classification=new FilamentClassifier(runner,message->{log.append(message).append("\n");if(sink!=null)sink.write(message);}).run(sm,fm,space.model,space.modelSettings);}
                                PlaneResult p=new PlaneResult(job,raw,z,t,session.folder,session.key());RunConfig nativeConfig=new RunConfig();nativeConfig.rescale=false;nativeConfig.settings=job.settings.copy();ScaleSpace nativeSpace=new ScaleSpace(plane,nativeConfig);
                                p.focal(nativeSpace,new PipelineResults.Focal(fl,null,null,null,null,null,null));p.filaments(nativeSpace,new PipelineResults.Filaments(sl,null,null,null,null,null,null));if(missing)p.missingClassification(missingSf,missingFa);else p.classification(classification);check();session.add(p);done++;if(missing)missingCompleted++;
                            }finally{ResultSaver.closeClassification(classification);plane.close();sl.close();fl.close();if(sm!=null)sm.close();if(fm!=null)fm.close();}
                        }}finally{if(!session.planes.isEmpty()){ReviewSession.enhanceDisplay(raw);session.save();if(show&&!stopped)reviewAtEnd=session;}if(reviewAtEnd!=session)session.close();}
                    }}finally{if(folders){for(ImagePlus[] list:loaded)for(ImagePlus image:list)if(reviewAtEnd==null||image!=reviewAtEnd.source)image.close();}}
                }
            }
            status="completed";report(done,total,"Completed - "+done+" planes saved"+(missingCompleted>0?" ("+missingCompleted+" black, not classified)":""));
            if(reviewAtEnd!=null){try{SwingUtilities.invokeAndWait(reviewAtEnd::open);}catch(Exception e){throw new IOException("Results saved, but review could not open: "+e,e);}}
            return output;
        }catch(Cancelled | JdllRunner.Cancelled e){status="stopped";reviewAtEnd=null;report(done,total,"Stopped; completed outputs retained");return output;}
        catch(Exception e){if(stopped){status="stopped";reviewAtEnd=null;report(done,total,"Stopped - incomplete plane discarded");return output;}error=e.toString();StringWriter trace=new StringWriter();e.printStackTrace(new PrintWriter(trace));log.append(trace);if(sink!=null)sink.write(trace.toString());throw e;}
        finally{try{if(output!=null){AtomicFiles.text(new File(output,"run.log"),log.toString());AtomicFiles.text(new File(output,"classifier_run_metadata.json"),"{\"version\":\""+RunConfig.VERSION+"\",\"status\":"+AtomicFiles.quote(status)+",\"error\":"+AtomicFiles.quote(error)+",\"planes_saved\":"+done+",\"planes_classified\":"+(done-missingCompleted)+",\"black_placeholder_planes\":"+missingCompleted+",\"missing_segmentation_accepted\":"+acceptedMissing+",\"missing_segmentation\":"+missingJson(missingPlanes)+",\"show_results_requested\":"+c.review+",\"review_opened\":"+(reviewAtEnd!=null)+",\"object_deletion_allowed\":false,\"raw_intensity_reference\":\"actin\",\"pairing\":"+pairingJson(inputs)+",\"raw_channel\":"+inputs[0].channel+",\"sf_label_channel\":"+inputs[1].channel+",\"fa_label_channel\":"+inputs[2].channel+"}");}}finally{activeRunner=null;BatchEngine.releaseClassifier();}}
    }
    private static String missingJson(List<OutputBundle.MissingPlane> planes){StringJoiner json=new StringJoiner(",","[","]");for(OutputBundle.MissingPlane plane:planes)json.add(plane.json());return json.toString();}
    private static String pairingJson(Input[] inputs){StringBuilder json=new StringBuilder("[");for(int i=0;i<3;i++){if(i>0)json.append(',');json.append("{\"role\":").append(AtomicFiles.quote(i==0?"raw_actin":i==1?"filament_labels":"focal_adhesion_labels")).append(",\"folder\":").append(AtomicFiles.quote(inputs[i].folder==null?null:inputs[i].folder.getAbsolutePath())).append(",\"files\":").append(fileList(inputs[i])).append(",\"suffix\":").append(AtomicFiles.quote(inputs[i].suffix)).append(",\"source\":").append(AtomicFiles.quote(inputs[i].images==null?null:inputs[i].images[0].getTitle())).append('}');}return json.append(']').toString();}
    private static String fileList(Input input){if(input.files==null)return "null";StringBuilder s=new StringBuilder("[");for(File f:input.files){if(s.length()>1)s.append(',');s.append(AtomicFiles.quote(f.getAbsolutePath()));}return s.append(']').toString();}
    private static File sourceFile(Pair pair,ImagePlus raw){if(pair.files.length>0)return pair.files[0];Object path=raw.getProperty("FilAdh.SourcePath");return path==null?null:RunConfig.path(path.toString());}
    private static ImagePlus resize(ImagePlus labels,ImagePlus target){ImageProcessor ip=labels.getProcessor().duplicate();ip.setInterpolationMethod(ImageProcessor.NONE);ImagePlus result=new ImagePlus(labels.getTitle(),ip.resize(target.getWidth(),target.getHeight()));result.setCalibration(target.getCalibration().copy());return result;}
    private static void ensureIds(ImagePlus original,ImagePlus scaled){Set<Integer> ids=new HashSet<Integer>();for(int i=0;i<original.getWidth()*original.getHeight();i++)if(original.getProcessor().getf(i)>0)ids.add((int)original.getProcessor().getf(i));for(int i=0;i<scaled.getWidth()*scaled.getHeight();i++)ids.remove((int)scaled.getProcessor().getf(i));if(!ids.isEmpty())throw new IllegalArgumentException("Downscaling would remove labelled objects "+ids+". Disable downscaling in Analysis settings to preserve all supplied objects.");}
}

