package org.filadh.fiji.v41;
import ij.*;import ij.process.*;import java.io.*;import java.util.*;import org.filadh.fiji.results.PhysicalCalibration;
/** Pair split fluorescence inputs by identity, then retain selected channels on a native ImageJ hyperstack. */
public final class SegmentationSources {
 private SegmentationSources(){}
 public static final class Pair {public final String key;public final File fa,sf;Pair(String key,File fa,File sf){this.key=key;this.fa=fa;this.sf=sf;}}
 public static List<Pair> pairs(List<File> fa,List<File> sf){if(fa.isEmpty()||sf.isEmpty())throw new IllegalArgumentException("Load inputs in both viewers.");if(fa.size()==1&&sf.size()==1)return Collections.singletonList(new Pair(key(sf.get(0)),fa.get(0),sf.get(0)));Map<String,File> a=index(fa),b=index(sf);if(!a.keySet().equals(b.keySet())){Set<String> missing=new TreeSet<String>(a.keySet()),extra=new TreeSet<String>(b.keySet());missing.removeAll(b.keySet());extra.removeAll(a.keySet());throw new IllegalArgumentException("Unpaired samples: no actin partner for "+missing+"; no adhesion partner for "+extra+". Use matching sample names (optional _FA/_SF or _GFP/_RFP endings).");}List<Pair> result=new ArrayList<Pair>();for(String name:a.keySet())result.add(new Pair(name,a.get(name),b.get(name)));return result;}
 private static Map<String,File> index(List<File> files){Map<String,File> result=new LinkedHashMap<String,File>();for(File file:files){if(!file.isFile())throw new IllegalArgumentException("Input no longer exists: "+file);String key=key(file);if(result.put(key,file)!=null)throw new IllegalArgumentException("Duplicate sample identity: "+key+". Choose one folder/run.");}return result;}
 public static String key(File file){return ResultPaths.stem(file.getName()).replaceFirst("(?i)^(?:fa|sf|gfp|rfp|actin)[_ -]+","").replaceFirst("(?i)[_ -]+(?:fa|sf|gfp|rfp|actin)$","");}
 public static void validate(ImagePlus fa,ImagePlus sf,int fc,int sc,RunConfig faConfig,RunConfig sfConfig){
  if(fa==sf&&fa.getNChannels()>1&&fc==sc)throw new IllegalArgumentException("Choose different channels when both analyses share a multichannel image.");
  if(fa.getWidth()!=sf.getWidth()||fa.getHeight()!=sf.getHeight()||fa.getNSlices()!=sf.getNSlices()||fa.getNFrames()!=sf.getNFrames())throw new IllegalArgumentException("The two viewers contain different image grids.\nFocal adhesions: "+dimensions(fa)+"\nActin filaments: "+dimensions(sf)+"\nLoad one multichannel source for both viewers, or separate images with matching X/Y/Z/T dimensions. No image has been resized or repeated across time.");
  if(fc<1||fc>fa.getNChannels()||sc<1||sc>sf.getNChannels())throw new IllegalArgumentException("Choose a valid channel in each input.");
  PhysicalCalibration a=PhysicalCalibration.require(fa,faConfig.settings),b=PhysicalCalibration.require(sf,sfConfig.settings);if(Math.abs(a.pixelWidthMicron-b.pixelWidthMicron)>a.pixelWidthMicron*.001||Math.abs(a.pixelHeightMicron-b.pixelHeightMicron)>a.pixelHeightMicron*.001)throw new IllegalArgumentException("The two input images have different physical pixel sizes. Check each image's calibration.");
 }
 private static String dimensions(ImagePlus image){return image.getTitle()+" — X="+image.getWidth()+", Y="+image.getHeight()+", C="+image.getNChannels()+", Z="+image.getNSlices()+", T="+image.getNFrames();}
 public static ImagePlus merge(ImagePlus fa,ImagePlus sf,int fc,int sc,String title){
  ImageStack stack=new ImageStack(fa.getWidth(),fa.getHeight());boolean floatData=fa.getBitDepth()!=sf.getBitDepth();
  for(int t=1;t<=fa.getNFrames();t++)for(int z=1;z<=fa.getNSlices();z++)for(int c=0;c<2;c++){ImagePlus image=c==0?fa:sf;ImageProcessor ip=image.getStack().getProcessor(image.getStackIndex(c==0?fc:sc,z,t)).duplicate();if(floatData)ip=ip.convertToFloatProcessor();stack.addSlice(c==0?"Focal adhesion intensity":"Actin intensity",ip);}
  ImagePlus merged=new ImagePlus(title,stack);merged.setDimensions(2,fa.getNSlices(),fa.getNFrames());merged.setOpenAsHyperStack(true);merged.setCalibration(fa.getCalibration().copy());return new CompositeImage(merged,CompositeImage.GRAYSCALE);
 }
}
