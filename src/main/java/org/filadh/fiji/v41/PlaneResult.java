package org.filadh.fiji.v41;

import ij.ImagePlus;
import ij.gui.*;
import ij.process.*;
import ij.plugin.filter.ThresholdToSelection;
import java.awt.Color;
import java.io.File;
import java.util.*;
import org.filadh.fiji.processing.*;
import org.filadh.fiji.results.*;
import org.filadh.fiji.domain.*;

/** Canonical masks are independent of the mutable ROI clones given to ImageJ. */
public final class PlaneResult implements AutoCloseable {
    public final int z,t,faChannel,sfChannel;
    public final File folder;
    public final RunConfig config;
    public int[] fa, sf;
    public float[] faProb, sfProb;
    public int[] classes;
    public MeasurementTable faTable,sfTable,classTable;
    public ImagePlus faLabels,sfLabels,classImage;
    public boolean placeholder,missingSf,missingFa;
    public final Map<String,Roi> rois=new LinkedHashMap<String,Roi>();
    public final Map<String,Integer> ids=new LinkedHashMap<String,Integer>();
    public final Set<String> faNames=new HashSet<String>();
    public final int width,height;
    private final String prefix;
    public PlaneResult(RunConfig c, ImagePlus source, int z,int t,File dir,String session) {
        config=c; this.z=z; this.t=t; folder=dir;
        width=source.getWidth(); height=source.getHeight(); faChannel=c.faChannel; sfChannel=c.sfChannel;
        prefix="FilAdh-"+session+"-Z"+z+"-T"+t+"-";
    }
    public void focal(ScaleSpace space, PipelineResults.Focal f) {
        fa=space.labels(f.labeledImage); faProb=f.probability==null?null:space.probability(f.probability);
        faTable=ScientificMeasurements.focalAdhesions(fa,faProb,space.raw,config.settings);
        faLabels=ImageOps.labelImage("Focal adhesions - object labels - Z"+z+" T"+t,fa,width,height);
        faLabels.setProperty("FilAdh.ResultType","FA_LABELS");
        faLabels.setCalibration(space.raw.getCalibration().copy());
        createRois(fa,true);
    }
    public void filaments(ScaleSpace space,PipelineResults.Filaments f) {
        sf=space.labels(f.labeledImage); sfProb=f.probability==null?null:space.probability(f.probability);
        sfTable=ScientificMeasurements.filaments(sf,sfProb,null,space.raw,config.settings);
        sfLabels=ImageOps.labelImage("Actin filaments - object labels - Z"+z+" T"+t,sf,width,height);
        sfLabels.setProperty("FilAdh.ResultType","SF_LABELS");
        sfLabels.setCalibration(space.raw.getCalibration().copy());
        createRois(sf,false);
    }
    public void classification(PipelineResults.Classification c) {
        classes=c.assignedClasses.clone(); classTable=c.measurements;
        Map<Integer,Integer> counts=new HashMap<Integer,Integer>();
        for(int id:sf) if(id>0) counts.put(id,counts.containsKey(id)?counts.get(id)+1:1);
        classTable.retainIds("Filament_ID",counts.keySet());
        double area=sfLabels.getCalibration().pixelWidth*sfLabels.getCalibration().pixelHeight;
        for(Map.Entry<Integer,Integer> e:counts.entrySet()) {
            Map<String,Object> values=new HashMap<String,Object>();
            values.put("Area_px",e.getValue()); values.put("Area_calibrated",e.getValue()*area);
            classTable.updateById("Filament_ID",e.getKey(),values);
        }
        classImage=new ImagePlus("Actin filaments - classes - Z"+z+" T"+t,new ByteProcessor(width,height));
        classImage.setProperty("FilAdh.ResultType","SF_CLASSES");
        classImage.setProp("FilAdh.LockOverlay","true");
        classImage.setLut(ImageOps.classifierLut()); classImage.setDisplayRange(0,255);
        classImage.setCalibration(sfLabels.getCalibration().copy());
        for(String name:rois.keySet()) if(!faNames.contains(name)) rois.get(name).setStrokeColor(classColor(ids.get(name)));
        rebuildClassImage();
        renameRois();
    }
    /** A deliberately unclassified plane: labels that existed are kept, class pixels stay black. */
    public void missingClassification(boolean sfMissing,boolean faMissing){
        placeholder=true;missingSf=sfMissing;missingFa=faMissing;classes=new int[ImageOps.maxLabel(sf)+1];
        classTable=new MeasurementTable("Filament_ID","Class_ID","Class_Label","Class_Color","Probability_Dorsal","Probability_Ventral","Probability_Peripheral","Winning_class_confidence","Area_px","Area_calibrated","Area_unit","FA_probability_threshold","FA_minimum_area_micron2","FA_minimum_area_resolved_px","FA_marker_distance_px","SF_probability_threshold","SF_minimum_skeleton_length_micron","SF_minimum_skeleton_length_resolved_px");
        classImage=new ImagePlus("Actin filaments - no segmentation - Z"+z+" T"+t,new ByteProcessor(width,height));classImage.setProperty("FilAdh.ResultType","SF_CLASSES");classImage.setProp("FilAdh.LockOverlay","true");classImage.setProperty("FilAdh.MissingSegmentation","true");classImage.setLut(ImageOps.classifierLut());classImage.setDisplayRange(0,255);classImage.setCalibration(sfLabels.getCalibration().copy());rebuildClassImage();
    }
    private void createRois(int[] labels,boolean focal) {
        int max=ImageOps.maxLabel(labels);
        int[] minX=new int[max+1],minY=new int[max+1],maxX=new int[max+1],maxY=new int[max+1];
        Arrays.fill(minX,width); Arrays.fill(minY,height); Arrays.fill(maxX,-1); Arrays.fill(maxY,-1);
        for(int i=0;i<labels.length;i++) if(labels[i]>0) {
            int id=labels[i],x=i%width,y=i/width;
            minX[id]=Math.min(minX[id],x); maxX[id]=Math.max(maxX[id],x);
            minY[id]=Math.min(minY[id],y); maxY[id]=Math.max(maxY[id],y);
        }
        for(int id=1;id<=max;id++) if(maxX[id]>=0) {
            int w=maxX[id]-minX[id]+1,h=maxY[id]-minY[id]+1;
            ByteProcessor mask=new ByteProcessor(w,h);
            for(int y=0;y<h;y++) for(int x=0;x<w;x++) if(labels[(y+minY[id])*width+x+minX[id]]==id) mask.set(x,y,255);
            mask.setThreshold(255,255,ImageProcessor.NO_LUT_UPDATE);
            Roi r=new ThresholdToSelection().convert(mask);
            if(r==null) continue;
            r.setLocation(minX[id],minY[id]);
            String name=prefix+(focal?"FA-":"SF-")+String.format(Locale.ROOT,"%05d",id);
            r.setName(displayName(focal,id)); r.setPosition(focal?faChannel:sfChannel,z,t);
            r.setStrokeColor(focal?new Color(60,230,90):Color.CYAN); r.setStrokeWidth(1.2);
            r.setProperty("FilAdh.ID",name); rois.put(name,r); ids.put(name,id);
            if(focal) faNames.add(name);
        }
    }
    public synchronized void remove(String name) {
        removeAll(Collections.singletonList(name));
    }
    public synchronized void removeAll(Collection<String> names) {
        Set<Integer> removedFa=new HashSet<Integer>(),removedSf=new HashSet<Integer>();
        for(String name:names){Integer id=ids.get(name);if(id==null)continue;(faNames.contains(name)?removedFa:removedSf).add(id);rois.remove(name);ids.remove(name);faNames.remove(name);}
        if(!removedFa.isEmpty()){Set<Integer> retained=new HashSet<Integer>();for(int i=0;i<fa.length;i++){if(removedFa.contains(fa[i]))fa[i]=0;if(fa[i]>0)retained.add(fa[i]);}faTable.retainIds("Object_ID",retained);writePixels(faLabels,fa);}
        if(!removedSf.isEmpty()){Set<Integer> retained=new HashSet<Integer>();for(int i=0;i<sf.length;i++){if(removedSf.contains(sf[i]))sf[i]=0;if(sf[i]>0)retained.add(sf[i]);}sfTable.retainIds("Object_ID",retained);if(classTable!=null)classTable.retainIds("Filament_ID",retained);writePixels(sfLabels,sf);}
        rebuildClassImage();
    }
    public synchronized void changeClass(int id,int cls) {
        if(classes==null || id<1 || id>=classes.length || cls<1 || cls>3) throw new IllegalArgumentException("Invalid fibre/class");
        classes[id]=cls;
        Map<String,Object> update=new HashMap<String,Object>();
        update.put("Class_ID",cls); update.put("Class_Label",FilamentClassifier.CLASSES[cls]);
        update.put("Class_Color",FilamentClassifier.classColor(cls));
        update.put("Winning_class_confidence",classTable.valueById("Filament_ID",id,"Probability_"+FilamentClassifier.CLASSES[cls]));
        classTable.updateById("Filament_ID",id,update);
        for(String name:rois.keySet()) if(!faNames.contains(name) && ids.get(name)==id) rois.get(name).setStrokeColor(classColor(id));
        rebuildClassImage();
        renameRois();
    }
    private String displayName(boolean focal,int id){return String.format(Locale.ROOT,"%s %05d%s - Z%d T%d",focal?"Focal adhesion":"Filament",id,!focal&&classes!=null&&id<classes.length?" - "+FilamentClassifier.CLASSES[classes[id]]:"",z,t);}
    private void renameRois(){for(String name:rois.keySet())rois.get(name).setName(displayName(faNames.contains(name),ids.get(name)));}
    public String objectName(String key){Roi roi=rois.get(key);return roi==null?"":roi.getName();}
    private static MeasurementTable copyTable(MeasurementTable table){if(table==null)return null;MeasurementTable copy=new MeasurementTable(table.columns().toArray(new String[0]));for(List<Object> row:table.rows())copy.addRow(row.toArray());return copy;}
    public synchronized Snapshot snapshot(){return new Snapshot(this);}
    public static final class Snapshot {
        private final int[] fa,sf,classes;
        private final MeasurementTable faTable,sfTable,classTable;
        private final Map<String,Roi> rois=new LinkedHashMap<String,Roi>();
        private final Map<String,Integer> ids;
        private final Set<String> faNames;
        public final long bytes;
        Snapshot(PlaneResult p){fa=p.fa==null?null:p.fa.clone();sf=p.sf==null?null:p.sf.clone();classes=p.classes==null?null:p.classes.clone();faTable=copyTable(p.faTable);sfTable=copyTable(p.sfTable);classTable=copyTable(p.classTable);for(String k:p.rois.keySet())rois.put(k,(Roi)p.rois.get(k).clone());ids=new LinkedHashMap<String,Integer>(p.ids);faNames=new HashSet<String>(p.faNames);bytes=4L*((fa==null?0:fa.length)+(sf==null?0:sf.length)+(classes==null?0:classes.length))+rois.size()*1024L;}
        public void restore(PlaneResult p){synchronized(p){p.fa=fa==null?null:fa.clone();p.sf=sf==null?null:sf.clone();p.classes=classes==null?null:classes.clone();p.faTable=copyTable(faTable);p.sfTable=copyTable(sfTable);p.classTable=copyTable(classTable);p.rois.clear();for(String k:rois.keySet())p.rois.put(k,(Roi)rois.get(k).clone());p.ids.clear();p.ids.putAll(ids);p.faNames.clear();p.faNames.addAll(faNames);if(p.fa!=null)writePixels(p.faLabels,p.fa);if(p.sf!=null)writePixels(p.sfLabels,p.sf);p.rebuildClassImage();}}
    }
    private Color classColor(int id) { return classes!=null && id<classes.length ? FilamentClassifier.classColorValue(classes[id]) : Color.CYAN; }
    private static void writePixels(ImagePlus image,int[] labels) {
        short[] pixels=(short[])image.getProcessor().getPixels();
        for(int i=0;i<labels.length;i++) pixels[i]=(short)labels[i];
        image.updateAndDraw();
    }
    public synchronized void rebuildClassImage() {
        if(classImage==null) return;
        byte[] pixels=(byte[])classImage.getProcessor().getPixels();
        for(int i=0;i<pixels.length;i++) pixels[i]=(byte)(sf[i]>0 && sf[i]<classes.length?classes[sf[i]]:0);
        Overlay overlay=new Overlay();
        for(String name:placeholder?Collections.<String>emptySet():faNames) {
            Roi r=(Roi)rois.get(name).clone(); r.setPosition(0);
            r.setStrokeColor(new Color(60,230,90,150)); r.setFillColor(new Color(60,230,90,110)); overlay.add(r);
        }
        overlay.selectable(false); overlay.setDraggable(false); classImage.setOverlay(overlay); classImage.updateAndDraw();
    }
    /** This plane belongs to its image-level OutputBundle; it has no separate export directory. */
    @Override public void close(){
        for(ImagePlus image:new ImagePlus[]{faLabels,sfLabels,classImage})if(image!=null){image.changes=false;image.close();image.flush();}
        faLabels=sfLabels=classImage=null;fa=sf=classes=null;faProb=sfProb=null;
        faTable=sfTable=classTable=null;rois.clear();ids.clear();faNames.clear();
    }
}
