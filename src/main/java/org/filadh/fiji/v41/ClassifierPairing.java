package org.filadh.fiji.v41;
import java.io.*;import java.util.*;
/** Match identities, never list positions. A single explicitly chosen triplet needs no name convention. */
public final class ClassifierPairing {
 private ClassifierPairing(){}
 public static List<ClassifierEngine.Pair> pairs(ClassifierEngine.Input[] inputs){
  if(inputs==null||inputs.length!=3)throw new IllegalArgumentException("Choose an actin image and both masks.");
  List<File[]> lists=new ArrayList<File[]>();boolean single=true;
  for(ClassifierEngine.Input input:inputs){
   if(input==null)throw new IllegalArgumentException("Choose all three inputs.");
   File[] files=input.files!=null?input.files:input.folder==null?null:input.folder.listFiles(f->f.isFile()&&ClassifierSources.supported(f));
   if(files==null||files.length==0)throw new IllegalArgumentException("Choose images or folders for all three inputs.");
   if(input.files==null)Arrays.sort(files,Comparator.comparing(File::getName));
   for(File file:files)if(!file.isFile())throw new IllegalArgumentException("This image is no longer available: "+file);
   lists.add(files);single&=files.length==1;
  }
  if(single){
   String known=null;for(File[] list:lists){OutputBundle.Entry entry=OutputBundle.forFile(list[0]);if(entry!=null){if(known!=null&&!known.equals(entry.key))throw new IllegalArgumentException("These saved masks belong to different images. Load one experiment folder to keep them together.");known=entry.key;}}
   return Collections.singletonList(new ClassifierEngine.Pair(known==null?ResultPaths.stem(lists.get(0)[0].getName()):known,lists.get(0)[0],lists.get(1)[0],lists.get(2)[0]));
  }
  List<Map<String,File>> indexes=new ArrayList<Map<String,File>>();
  for(int role=0;role<3;role++){
   Map<String,File> index=new LinkedHashMap<String,File>();ClassifierEngine.Input input=inputs[role];
   for(File file:lists.get(role)){String key;
    if(!input.suffix.isEmpty()){key=ResultPaths.stem(file.getName());if(!key.endsWith(input.suffix))continue;key=key.substring(0,key.length()-input.suffix.length());}
    else key=key(file,role);
    if(key.isEmpty()||index.put(key,file)!=null)throw new IllegalArgumentException("More than one input has the identity '"+key+"'. Choose a single experiment/run or set filename endings in Analysis settings.");
   }
   if(index.isEmpty())throw new IllegalArgumentException("No input matches filename ending '"+input.suffix+"'.");indexes.add(index);
  }
  Set<String> keys=indexes.get(0).keySet();
  for(int role=1;role<3;role++)if(!indexes.get(role).keySet().equals(keys)){Set<String> missing=new TreeSet<String>(keys),extra=new TreeSet<String>(indexes.get(role).keySet());missing.removeAll(indexes.get(role).keySet());extra.removeAll(keys);throw new IllegalArgumentException((role==1?"Filament":"Adhesion")+" masks: missing pairs "+missing+"; unmatched files "+extra+". Load a FilAdh experiment folder, or set filename endings in Analysis settings.");}
  List<ClassifierEngine.Pair> result=new ArrayList<ClassifierEngine.Pair>();for(String key:keys)result.add(new ClassifierEngine.Pair(key,indexes.get(0).get(key),indexes.get(1).get(key),indexes.get(2).get(key)));return result;
 }
 private static String key(File file,int role){
  OutputBundle.Entry entry=OutputBundle.forFile(file);if(entry!=null)return entry.key;
  String stem=ResultPaths.stem(file.getName());
  String markers=role==0?"actin|raw|original|image":role==1?"sf|filaments?|filament[_ -]?(?:labels?|masks?)|sf[_ -]?(?:labels?|masks?)":"fa|adhesions?|focal[_ -]?adhesions?|(?:fa|adhesions?|focal[_ -]?adhesions?)[_ -]?(?:labels?|masks?)";
  String generic=role==0?"(?:actin|raw|original)(?:[_ -]?image)?|original_with_rois":"(?:"+markers+")|(?:labels?|masks?)";
  if(stem.matches("(?i)(?:"+generic+")")){File parent=file.getParentFile();if(parent!=null&&parent.getName().matches("Z[0-9]+_T[0-9]+"))parent=parent.getParentFile();if(parent!=null)return legacy(parent.getName());}
  String result=stem.replaceFirst("(?i)^\\s*(?:"+markers+")[_ -]+","").replaceFirst("(?i)[_ -]+(?:"+markers+")$","");return result;
 }
 private static String legacy(String name){String key=name.replaceFirst("^[0-9]{3}_","");return key.replaceFirst("(?i)(\\.ome)?\\.(tiff?|nd2|czi|lif|lsm|vsi|oir|oib|ims)(_S[0-9]+)$","$3");}
}
