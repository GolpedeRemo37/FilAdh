package org.filadh.fiji.v41;

import ij.Macro;
import ij.ImagePlus;
import java.io.File;
import java.util.*;
import org.filadh.fiji.domain.PipelineSettings;

/** One immutable-in-practice snapshot is made before starting a worker. */
public final class RunConfig {
    public static final String VERSION = "4.2.0";
    public final Map<String,double[]> pixelOverrides=new LinkedHashMap<String,double[]>();
    public static String pixelKey(File file,ImagePlus image,int series) {
        return (file==null?"image:"+(image==null?0:image.getID()):file.getAbsoluteFile().toPath().normalize().toString())+"#series="+series;
    }
    public static File path(String text) {
        String s=text==null?"":text.trim();
        while(s.length()>1&&((s.startsWith("\"")&&s.endsWith("\""))||(s.startsWith("'")&&s.endsWith("'"))))s=s.substring(1,s.length()-1).trim();
        if(s.indexOf('"')>=0)throw new IllegalArgumentException("Remove unmatched quotes from the folder path: "+s);
        return new File(s);
    }
    public RunConfig forInput(File file,ImagePlus image,int series) {
        RunConfig c=new RunConfig();c.input=input;c.files=files==null?null:files.clone();c.allowSharedChannel=allowSharedChannel;c.output=output;c.image=this.image;c.faChannel=faChannel;c.sfChannel=sfChannel;c.series=this.series;c.z=z;c.t=t;
        c.faFiles=faFiles==null?null:faFiles.clone();c.sfFiles=sfFiles==null?null:sfFiles.clone();c.faImages=faImages;c.sfImages=sfImages;
        c.allSeries=allSeries;c.allZ=allZ;c.allT=allT;c.classify=classify;c.review=review;c.rescale=rescale;c.targetPixel=targetPixel;c.settings=settings.copy();c.allowMissingSegmentation=allowMissingSegmentation;
        copyRangesTo(c);
        c.pixelOverrides.putAll(pixelOverrides);
        double[] xy=pixelOverrides.get(pixelKey(file,image,series));
        if(xy!=null){c.settings.useManualPixelSize=true;c.settings.manualPixelWidthMicron=xy[0];c.settings.manualPixelHeightMicron=xy[1];}
        return c;
    }
    public String encodedPixelOverrides(){StringBuilder s=new StringBuilder();for(Map.Entry<String,double[]> e:pixelOverrides.entrySet()){if(s.length()>0)s.append(';');s.append(java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(e.getKey().getBytes(java.nio.charset.StandardCharsets.UTF_8))).append(':').append(e.getValue()[0]).append(':').append(e.getValue()[1]);}return s.toString();}
    public File input, output;
    public File[] files,faFiles,sfFiles;
    public ImagePlus[] faImages,sfImages;
    public boolean separateInputs(){return faFiles!=null||sfFiles!=null||faImages!=null||sfImages!=null;}
    public static String encodeFiles(File[] files){StringJoiner s=new StringJoiner(",");if(files!=null)for(File f:files)s.add(Base64.getUrlEncoder().withoutPadding().encodeToString(f.getAbsolutePath().getBytes(java.nio.charset.StandardCharsets.UTF_8)));return s.toString();}
    private static File[] decodeFiles(String value){if(value.isEmpty())return null;String[] items=value.split(",");File[] files=new File[items.length];for(int i=0;i<files.length;i++)files[i]=path(new String(Base64.getUrlDecoder().decode(items[i]),java.nio.charset.StandardCharsets.UTF_8));return files;}

    public boolean allowSharedChannel;
    public String encodedFiles(){StringJoiner text=new StringJoiner(",");if(files!=null)for(File f:files)text.add(Base64.getUrlEncoder().withoutPadding().encodeToString(f.getAbsolutePath().getBytes(java.nio.charset.StandardCharsets.UTF_8)));return text.toString();}
    public ImagePlus image;
    public int faChannel = 0, sfChannel = 0, series = 1, z = 1, t = 1;
    public int zFrom,zTo,zStep=1,tFrom,tTo,tStep=1,seriesFrom,seriesTo,seriesStep=1;
    public int[] zSelected,tSelected,seriesSelected;
    public void copyRangesTo(RunConfig c){c.zFrom=zFrom;c.zTo=zTo;c.zStep=zStep;c.tFrom=tFrom;c.tTo=tTo;c.tStep=tStep;c.seriesFrom=seriesFrom;c.seriesTo=seriesTo;c.seriesStep=seriesStep;c.zSelected=zSelected==null?null:zSelected.clone();c.tSelected=tSelected==null?null:tSelected.clone();c.seriesSelected=seriesSelected==null?null:seriesSelected.clone();}
    public int[] zBounds(int max){return selectedBounds("Z",zSelected,max,zFrom,zTo,zStep,allZ,z);}
    public int[] tBounds(int max){return selectedBounds("T",tSelected,max,tFrom,tTo,tStep,allT,t);}
    public int[] seriesBounds(int max){return selectedBounds("Series",seriesSelected,max,seriesFrom,seriesTo,seriesStep,allSeries,series);}
    private static int[] selectedBounds(String axis,int[] selected,int max,int from,int to,int step,boolean all,int current){if(selected==null)return bounds(axis,from,to,step,all,current,max);if(selected.length==0)throw new IllegalArgumentException(axis+": select at least one index.");int prev=0;for(int n:selected){if(n<=prev||n>max)throw new IllegalArgumentException(axis+" selection must contain distinct, increasing indices within 1.."+max);prev=n;}return new int[]{selected[0],selected[selected.length-1],1};}
    private static boolean includes(int[] selected,int value){return selected==null||Arrays.binarySearch(selected,value)>=0;}
    public boolean includesZ(int value){return includes(zSelected,value);}public boolean includesT(int value){return includes(tSelected,value);}public boolean includesSeries(int value){return includes(seriesSelected,value);}
    public int countZ(int max){return count(zBounds(max),zSelected);}public int countT(int max){return count(tBounds(max),tSelected);}public int countSeries(int max){return count(seriesBounds(max),seriesSelected);}
    private static int count(int[] bounds,int[] selection){return selection==null?(bounds[1]-bounds[0])/bounds[2]+1:selection.length;}
    private static int[] bounds(String axis,int from,int to,int step,boolean all,int current,int max){int first=from>0?from:all?1:current,last=from>0?to:all?max:current,stride=from>0?step:1;if(first<1||last<first||last>max||stride<1||stride>last-first+1)throw new IllegalArgumentException(axis+" selection "+first+".."+last+" is outside 1.."+max+" (both limits inclusive), or its step is invalid.");return new int[]{first,last,stride};}
    public String rangeOptions(){String s="";if(zFrom>0)s+=" z_from="+zFrom+" z_to="+zTo+" z_step="+zStep;if(tFrom>0)s+=" t_from="+tFrom+" t_to="+tTo+" t_step="+tStep;if(seriesFrom>0)s+=" series_from="+seriesFrom+" series_to="+seriesTo+" series_step="+seriesStep;if(zSelected!=null)s+=" z_indices="+indices(zSelected);if(tSelected!=null)s+=" t_indices="+indices(tSelected);if(seriesSelected!=null)s+=" series_indices="+indices(seriesSelected);return s;}
    private static String indices(int[] values){StringJoiner s=new StringJoiner(",");for(int n:values)s.add(Integer.toString(n));return s.toString();}
    private static int[] parseIndices(String value){if(value.isEmpty())return null;String[] parts=value.split(",",-1);int[] out=new int[parts.length];try{for(int i=0;i<parts.length;i++)out[i]=Integer.parseInt(parts[i].trim());}catch(NumberFormatException e){throw new IllegalArgumentException("Indices must be comma-separated positive integers.");}return out;}
    public boolean allSeries = true, allZ = true, allT = true, classify = true;
    public boolean review = true, rescale = true, allowMissingSegmentation = false;
    public double targetPixel = 0.108;
    public PipelineSettings settings = new PipelineSettings();

    public RunConfig() {
        settings.showResults = false;
        settings.showIntermediate = false;
        settings.saveResults = true;
        settings.openRoiReview = true;
        settings.showFaContextInClassification = true;
    }
    public void validate() {
        if (input == null && image == null && files == null && !separateInputs()) throw new IllegalArgumentException("Open an image in Fiji or choose an input folder.");
        if(files!=null){if(files.length==0)throw new IllegalArgumentException("No input images selected.");for(File file:files)if(file==null||!file.isFile())throw new IllegalArgumentException("Input image is unavailable: "+file);}
        if(separateInputs()){
            if(faChannel<1||sfChannel<1)throw new IllegalArgumentException("Separate inputs require both analyses enabled.");
            if((faFiles==null)!=(sfFiles==null)||(faImages==null)!=(sfImages==null)||faFiles==null&&faImages==null)throw new IllegalArgumentException("Choose both saved inputs, or both current previews.");
            for(File[] list:new File[][]{faFiles,sfFiles})if(list!=null){if(list.length==0)throw new IllegalArgumentException("Empty input collection.");for(File file:list)if(file==null||!file.isFile())throw new IllegalArgumentException("Input is unavailable: "+file);}
        }
        if (input != null && !input.exists()) throw new IllegalArgumentException("Input does not exist: " + input);
        if (output == null) throw new IllegalArgumentException("Choose an output folder before Run.");
        if (faChannel < 0 || sfChannel < 0 || (faChannel == 0 && sfChannel == 0)) throw new IllegalArgumentException("Enable at least one channel (0 disables a channel).");
        if (faChannel > 0 && faChannel == sfChannel && !separateInputs() && !(allowSharedChannel&&faChannel==1)) throw new IllegalArgumentException("FA and actin must use different channels.");
        if (classify && (faChannel == 0 || sfChannel == 0)) throw new IllegalArgumentException("Classification needs both FA and actin channels.");
        if (!Double.isFinite(targetPixel) || targetPixel < 0.01 || targetPixel > 10) throw new IllegalArgumentException("Invalid target pixel size.");
        if(!Double.isFinite(settings.faThreshold)||settings.faThreshold<0||settings.faThreshold>1||!Double.isFinite(settings.sfThreshold)||settings.sfThreshold<0||settings.sfThreshold>1)throw new IllegalArgumentException("Model thresholds must be between 0 and 1.");
        if(!Double.isFinite(settings.faMinimumAreaMicron2)||settings.faMinimumAreaMicron2<=0||!Double.isFinite(settings.sfMinimumSkeletonLengthMicron)||settings.sfMinimumSkeletonLengthMicron<=0)throw new IllegalArgumentException("Physical size limits must be positive finite numbers.");
        for(double[] xy:pixelOverrides.values())if(xy==null||xy.length!=2||!Double.isFinite(xy[0]+xy[1])||xy[0]<=0||xy[1]<=0)throw new IllegalArgumentException("Scoped pixel sizes must be positive.");
        for(int[] r:new int[][]{{zFrom,zTo,zStep},{tFrom,tTo,tStep},{seriesFrom,seriesTo,seriesStep}})if(r[0]<0||r[1]<0||r[2]<1||(r[0]==0)!=(r[1]==0)||r[0]>r[1]||r[0]>0&&r[2]>r[1]-r[0]+1)throw new IllegalArgumentException("Ranges require positive first/last indices and step; both limits are inclusive.");
    }
    public static RunConfig fromOptions(String options) {
        RunConfig c = new RunConfig();
        String encoded=value(options,"input_files","");if(!encoded.isEmpty()){String[] paths=encoded.split(",");c.files=new File[paths.length];for(int i=0;i<paths.length;i++)c.files[i]=path(new String(Base64.getUrlDecoder().decode(paths[i]),java.nio.charset.StandardCharsets.UTF_8));}
        c.faFiles=decodeFiles(value(options,"fa_files",""));c.sfFiles=decodeFiles(value(options,"sf_files",""));
        for(int role=0;role<2;role++){String folder=value(options,role==0?"fa_input":"sf_input","");if(!folder.isEmpty()){File[] selected=ClassifierSources.expand(Collections.singletonList(path(folder))).toArray(new File[0]);if(role==0)c.faFiles=selected;else c.sfFiles=selected;}}
        c.allowSharedChannel=bool(options,"allow_shared_channel",false);
        String input = value(options, "input", "");
        if (!input.isEmpty()) c.input = path(input);
        c.output = path(value(options, "output", ""));
        if (value(options, "output", "").isEmpty()) c.output = null;
        c.faChannel = integer(options, "fa_channel", 0);
        c.sfChannel = integer(options, "sf_channel", 0);
        c.classify = bool(options, "classify", c.faChannel > 0 && c.sfChannel > 0);
        c.allSeries = bool(options, "all_series", true);
        c.allZ = bool(options, "all_z", true);
        c.allT = bool(options, "all_t", true);
        c.series = integer(options, "series", 1);
        c.z = integer(options, "z", 1); c.t = integer(options, "t", 1);
        c.zFrom=integer(options,"z_from",0);c.zTo=integer(options,"z_to",c.zFrom);c.zStep=integer(options,"z_step",1);c.tFrom=integer(options,"t_from",0);c.tTo=integer(options,"t_to",c.tFrom);c.tStep=integer(options,"t_step",1);c.seriesFrom=integer(options,"series_from",0);c.seriesTo=integer(options,"series_to",c.seriesFrom);c.seriesStep=integer(options,"series_step",1);
        c.zSelected=parseIndices(value(options,"z_indices",""));c.tSelected=parseIndices(value(options,"t_indices",""));c.seriesSelected=parseIndices(value(options,"series_indices",""));
        c.review = bool(options, "review", true);
        c.allowMissingSegmentation=bool(options,"allow_missing_segmentation",false);
        c.rescale = bool(options, "rescale", true);
        c.targetPixel = number(options, "target_pixel_um", .108);
        double pixel = number(options, "pixel_um", 0);
        if (pixel > 0) {
            c.settings.useManualPixelSize = true;
            c.settings.manualPixelWidthMicron = number(options, "pixel_x_um", pixel);
            c.settings.manualPixelHeightMicron = number(options, "pixel_y_um", pixel);
        }
        c.settings.faThreshold = number(options, "fa_threshold", .5);
        c.settings.sfThreshold = number(options, "sf_threshold", .975);
        c.settings.faMinimumAreaMicron2 = number(options, "fa_min_area_um2", .1);
        c.settings.sfMinimumSkeletonLengthMicron = number(options, "sf_min_length_um", 1.5);
        String columns = value(options, "columns", "all");
        if (!columns.equals("all")) c.settings.selectedMeasurementColumns = new ArrayList<String>(Arrays.asList(columns.split(",")));
        String scoped=value(options,"pixel_overrides","");if(!scoped.isEmpty())for(String entry:scoped.split(";")){String[] part=entry.split(":");if(part.length!=3)throw new IllegalArgumentException("Invalid scoped pixel calibration.");c.pixelOverrides.put(new String(java.util.Base64.getUrlDecoder().decode(part[0]),java.nio.charset.StandardCharsets.UTF_8),new double[]{Double.parseDouble(part[1]),Double.parseDouble(part[2])});}
        return c;
    }
    private static int integer(String s, String k, int v) {double n=number(s,k,v);if(!Double.isFinite(n)||n!=Math.rint(n)||n<Integer.MIN_VALUE||n>Integer.MAX_VALUE)throw new IllegalArgumentException(k+" must be an integer.");return (int)n;}
    private static double number(String s, String k, double v) { return Double.parseDouble(value(s,k,""+v)); }
    private static boolean bool(String s, String k, boolean v) { return Boolean.parseBoolean(value(s,k,""+v)); }
    private static String value(String s,String key,String fallback) {
        // ImageJ Macro.getValue matches suffixes: series can accidentally read all_series.
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?:^|\\s)"+java.util.regex.Pattern.quote(key)+"=(?:\\[([^\\]]*)\\]|\"([^\"]*)\"|([^\\s]+))").matcher(s==null?"":s);
        if(!m.find())return fallback;
        return m.group(1)!=null?m.group(1):m.group(2)!=null?m.group(2):m.group(3);
    }
}
