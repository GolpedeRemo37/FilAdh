package org.filadh.fiji.v41;
import ij.*;import ij.gui.Roi;import ij.process.*;import java.io.*;import java.nio.file.*;import java.util.*;import org.filadh.fiji.results.MeasurementTable;import org.filadh.fiji.processing.ImageOps;
/** Full-grid inputs for the next step, linked by a small versioned manifest. */
public final class OutputBundle {
 public static final String MANIFEST="filadh-inputs.properties";
 private OutputBundle(){}
 public static void bind(ReviewSession session,String name,File source,int series,int count,int rawChannel){session.exportName=name;session.exportPath=source;session.exportSeries=series;session.exportSeriesCount=count;session.exportChannel=rawChannel;}
 public static void save(ReviewSession session){
  if(session.planes.isEmpty())return;
  File raw=new File(session.folder,"Actin_image.tif");if(session.planes.get(0).sfLabels!=null&&!raw.isFile())saveVolume(session,-1,raw);
  String[] names={"FA_labels.tif","SF_labels.tif","SF_classes.tif"};
  for(int role=0;role<3;role++)saveVolume(session,role,new File(session.folder,names[role]));
  for(int role=0;role<3;role++)table(session,role);
  for(int role=0;role<2;role++){if(!new File(session.folder,names[role]).isFile())continue;List<Roi> rois=new ArrayList<Roi>();for(PlaneResult p:session.planes)for(String key:p.rois.keySet())if(p.faNames.contains(key)==(role==0)){Roi copy=AtomicFiles.copyRoi(p.rois.get(key));copy.setPosition(1,p.z,p.t);rois.add(copy);}AtomicFiles.rois(rois,new File(session.folder,role==0?"FA_ROIs.zip":"SF_ROIs.zip"));}
  Properties props=new Properties();props.setProperty("schema","1");props.setProperty("source_name",session.exportName);props.setProperty("source_path",session.exportPath==null?"":session.exportPath.getAbsolutePath());props.setProperty("source_series",Integer.toString(session.exportSeries));props.setProperty("source_series_count",Integer.toString(session.exportSeriesCount));props.setProperty("raw_channel",Integer.toString(session.exportChannel));for(String role:new String[]{"Fa","Sf"}){Object path=session.source.getProperty("FilAdh."+role+"Source");if(path!=null)props.setProperty(role.toLowerCase(java.util.Locale.ROOT)+"_source_path",path.toString());String channel=session.source.getProp("FilAdh."+role+"InputChannel");if(channel!=null)props.setProperty(role.toLowerCase(java.util.Locale.ROOT)+"_input_channel",channel);}
  if(raw.isFile())props.setProperty("raw","Actin_image.tif");if(new File(session.folder,names[0]).isFile())props.setProperty("fa",names[0]);if(new File(session.folder,names[1]).isFile())props.setProperty("sf",names[1]);
  StringJoiner covered=new StringJoiner(";"),sfCovered=new StringJoiner(";"),faCovered=new StringJoiner(";"),missing=new StringJoiner(";");for(PlaneResult p:session.planes){String coordinate=p.z+","+p.t;if(!p.placeholder)covered.add(coordinate);if(p.sfLabels!=null&&!p.missingSf)sfCovered.add(coordinate);if(p.faLabels!=null&&!p.missingFa)faCovered.add(coordinate);if(p.placeholder)missing.add(coordinate+","+(p.missingSf?"SF":"")+(p.missingSf&&p.missingFa?"+":"")+(p.missingFa?"FA":""));}props.setProperty("processed_planes",covered.toString());props.setProperty("sf_processed_planes",sfCovered.toString());props.setProperty("fa_processed_planes",faCovered.toString());props.setProperty("missing_segmentation_planes",missing.toString());
  try{StringWriter text=new StringWriter();props.store(text,"FilAdh inputs: masks use original X/Y/Z/T coordinates; missing planes are not observations");AtomicFiles.text(new File(session.folder,MANIFEST),text.toString());}catch(IOException e){throw new IllegalStateException(e);}
 }
 private static void saveVolume(ReviewSession session,int role,File file){ImagePlus image=volume(session,role);if(image!=null)try{AtomicFiles.tiff(image,file);}finally{image.flush();}}
 private static ImagePlus volume(ReviewSession s,int role){
  ImagePlus source=s.source;Map<Integer,ImagePlus> values=new HashMap<Integer,ImagePlus>();int depth=role<0?source.getBitDepth():role==2?8:16;
  if(role>=0){for(PlaneResult p:s.planes){ImagePlus value=role==0?p.faLabels:role==1?p.sfLabels:p.classImage;if(value!=null){values.put((p.t-1)*source.getNSlices()+p.z,value);depth=Math.max(depth,value.getBitDepth());}}if(values.isEmpty())return null;}
  ImageStack stack=new ImageStack(source.getWidth(),source.getHeight());ImageProcessor blank=depth==8?new ByteProcessor(source.getWidth(),source.getHeight()):depth==16?new ShortProcessor(source.getWidth(),source.getHeight()):new FloatProcessor(source.getWidth(),source.getHeight());
  for(int t=1;t<=source.getNFrames();t++)for(int z=1;z<=source.getNSlices();z++){ImageProcessor ip;if(role<0)ip=source.getStack().getProcessor(source.getStackIndex(s.exportChannel,z,t));else{ImagePlus plane=values.get((t-1)*source.getNSlices()+z);ip=plane==null?blank:plane.getProcessor();if(ip.getBitDepth()!=depth)ip=depth==32?ip.convertToFloat():depth==16?ip.convertToShort(false):ip.convertToByte(false);}stack.addSlice("Z"+z+" T"+t,ip);}
  ImagePlus result=new ImagePlus(role<0?"Actin intensity":role==0?"Focal adhesion labels":role==1?"Filament labels":"Filament classes",stack);result.setDimensions(1,source.getNSlices(),source.getNFrames());result.setOpenAsHyperStack(true);result.setCalibration(source.getCalibration().copy());if(role==2)result.setLut(ImageOps.classifierLut());return result;
 }
 private static void table(ReviewSession s,int role){
  MeasurementTable combined=null;
  for(PlaneResult p:s.planes){MeasurementTable original=role==0?p.faTable:role==1?p.sfTable:p.classTable;if(original==null)continue;MeasurementTable selected=original.selectColumns(p.config.settings.selectedMeasurementColumns);if(selected==null)continue;
   if(combined==null){List<String> columns=new ArrayList<String>(Arrays.asList("Source_series","Z","T"));columns.addAll(selected.columns());combined=new MeasurementTable(columns.toArray(new String[0]));}
   for(List<Object> row:selected.rows()){List<Object> values=new ArrayList<Object>(Arrays.<Object>asList(s.exportSeries,p.z,p.t));values.addAll(row);combined.addRow(values.toArray());}
  }
  if(combined!=null)AtomicFiles.csv(combined,combined.columns(),new File(s.folder,role==0?"FA_measurements.csv":role==1?"SF_measurements.csv":"SF_classification.csv"));
 }
 public static final class Entry {
  public final File folder;public final Properties props;public final File[] files=new File[3];public final Set<String> coverage=new LinkedHashSet<String>(),sfCoverage=new LinkedHashSet<String>(),faCoverage=new LinkedHashSet<String>();public final String key;
  Entry(File dir)throws IOException{folder=dir.getAbsoluteFile();props=new Properties();try(Reader reader=new InputStreamReader(new FileInputStream(new File(folder,MANIFEST)),java.nio.charset.StandardCharsets.UTF_8)){props.load(reader);}if(!"1".equals(props.getProperty("schema")))throw new IOException("Unsupported FilAdh input manifest: "+folder);
   String[] roles={"raw","sf","fa"};for(int i=0;i<3;i++){String relative=props.getProperty(roles[i]);if(relative==null)continue;Path path=folder.toPath().resolve(relative).normalize();if(!path.startsWith(folder.toPath().normalize()))throw new IOException("Input path leaves the result folder: "+relative);files[i]=path.toFile();if(!files[i].isFile())throw new IOException("Missing saved input: "+files[i]);}
   readCoverage(props.getProperty("processed_planes",""),coverage);readCoverage(props.getProperty("sf_processed_planes",props.getProperty("processed_planes","")),sfCoverage);readCoverage(props.getProperty("fa_processed_planes",props.getProperty("processed_planes","")),faCoverage);String source=props.getProperty("source_name",folder.getName());key=ResultPaths.stem(source)+(seriesCount()>1?"__S"+series():"");
  }
  private static void readCoverage(String text,Set<String> dest){for(String coordinate:text.split(";"))if(!coordinate.isEmpty())dest.add(coordinate);}
  public boolean covers(int role,int z,int t){return (role==1?sfCoverage:faCoverage).contains(z+","+t);}
  public int series(){return Integer.parseInt(props.getProperty("source_series","1"));}public int seriesCount(){return Integer.parseInt(props.getProperty("source_series_count","1"));}public boolean complete(){return files[0]!=null&&files[1]!=null&&files[2]!=null;}
 }
 public static Entry forFile(File file){if(file==null||file.getParentFile()==null||!new File(file.getParentFile(),MANIFEST).isFile())return null;try{Entry e=new Entry(file.getParentFile());for(File input:e.files)if(input!=null&&input.equals(file.getAbsoluteFile()))return e;return null;}catch(IOException e){throw new IllegalArgumentException(e.getMessage(),e);}}
 public static List<Entry> discover(List<File> roots){LinkedHashMap<String,Entry> found=new LinkedHashMap<String,Entry>();for(File root:roots)if(root.isDirectory())scan(root,0,found);return new ArrayList<Entry>(found.values());}
 private static void scan(File dir,int depth,Map<String,Entry> found){if(Files.isSymbolicLink(dir.toPath()))return;if(new File(dir,MANIFEST).isFile()){try{Entry entry=new Entry(dir);found.put(dir.getAbsolutePath(),entry);}catch(IOException e){throw new IllegalArgumentException(e.getMessage(),e);}return;}if(depth>=4)return;File[] children=dir.listFiles(File::isDirectory);if(children==null)return;Arrays.sort(children,Comparator.comparing(File::getName));for(File child:children)scan(child,depth+1,found);}
 public static void suggest(Entry entry,RunConfig c){
  c.zSelected=null;c.tSelected=null;c.seriesSelected=null;
  TreeSet<Integer> zs=new TreeSet<Integer>(),ts=new TreeSet<Integer>();for(String key:entry.coverage){String[] xy=key.split(",");zs.add(Integer.parseInt(xy[0]));ts.add(Integer.parseInt(xy[1]));}if(zs.isEmpty()||ts.isEmpty())return;
  if(zs.size()*ts.size()!=entry.coverage.size()){String[] first=entry.coverage.iterator().next().split(",");c.allZ=false;c.allT=false;c.zFrom=c.zTo=Integer.parseInt(first[0]);c.zStep=1;c.tFrom=c.tTo=Integer.parseInt(first[1]);c.tStep=1;return;}
  if(step(zs)<1||step(ts)<1){c.allZ=false;c.allT=false;c.zFrom=c.zTo=c.tFrom=c.tTo=0;c.zSelected=zs.stream().mapToInt(Integer::intValue).toArray();c.tSelected=ts.stream().mapToInt(Integer::intValue).toArray();return;}
  c.allZ=false;c.allT=false;c.zFrom=zs.first();c.zTo=zs.last();c.zStep=step(zs);c.tFrom=ts.first();c.tTo=ts.last();c.tStep=step(ts);
 }
 private static int step(TreeSet<Integer> values){if(values.size()<2)return 1;int previous=values.first(),step=0;for(int value:values){if(value==previous)continue;if(step==0)step=value-previous;else if(value-previous!=step)return -1;previous=value;}return step;}
 public static final class MissingPlane {
  public final String image;public final int series,z,t,rawChannel,sfChannel,faChannel;public final boolean sfMissing,faMissing;public final String sfPath,faPath;
  MissingPlane(String image,int series,int z,int t,int rawChannel,int sfChannel,int faChannel,boolean sfMissing,boolean faMissing,File[] files){this.image=image;this.series=series;this.z=z;this.t=t;this.rawChannel=rawChannel;this.sfChannel=sfChannel;this.faChannel=faChannel;this.sfMissing=sfMissing;this.faMissing=faMissing;sfPath=files[1].getAbsolutePath();faPath=files[2].getAbsolutePath();}
  public String description(){return image+"  |  S"+series+" · Z"+z+" · T"+t+"  |  Actin C"+rawChannel+"  |  Missing: "+(sfMissing?"filament mask C"+sfChannel:"")+(sfMissing&&faMissing?", ":"")+(faMissing?"adhesion mask C"+faChannel:"");}
  public String json(){return "{\"image\":"+AtomicFiles.quote(image)+",\"series\":"+series+",\"z\":"+z+",\"t\":"+t+",\"actin_channel\":"+rawChannel+",\"filament_mask_channel\":"+sfChannel+",\"adhesion_mask_channel\":"+faChannel+",\"missing_filament_mask\":"+sfMissing+",\"missing_adhesion_mask\":"+faMissing+",\"filament_mask_path\":"+AtomicFiles.quote(sfPath)+",\"adhesion_mask_path\":"+AtomicFiles.quote(faPath)+"}";}
 }
 public static List<MissingPlane> missingCoverage(File[] files,RunConfig c,int maxZ,int maxT,int series,int rawC,int sfC,int faC,String name){
  List<MissingPlane> result=new ArrayList<MissingPlane>();if(files==null||files.length!=3)return result;Entry sf=forFile(files[1]),fa=forFile(files[2]);if(sf==null&&fa==null)return result;int[] zs=c.zBounds(maxZ),ts=c.tBounds(maxT);
  for(int t=ts[0];t<=ts[1];t+=ts[2])for(int z=zs[0];z<=zs[1];z+=zs[2])if(c.includesT(t)&&c.includesZ(z)){boolean missingSf=sf!=null&&!sf.covers(1,z,t),missingFa=fa!=null&&!fa.covers(2,z,t);if(missingSf||missingFa)result.add(new MissingPlane(name,series,z,t,rawC,sfC,faC,missingSf,missingFa,files));}return result;
 }
 public static void checkCoverage(File[] files,RunConfig c,int maxZ,int maxT){int[] zs=c.zBounds(maxZ),ts=c.tBounds(maxT);for(int i=1;i<3;i++){Entry e=forFile(files[i]);if(e==null)continue;for(int t=ts[0];t<=ts[1];t+=ts[2])for(int z=zs[0];z<=zs[1];z+=zs[2])if(c.includesT(t)&&c.includesZ(z)&&!e.covers(i,z,t))throw new IllegalArgumentException("Z"+z+" T"+t+" was not segmented in "+e.folder+". Choose saved planes in Analysis settings.");}}
}


