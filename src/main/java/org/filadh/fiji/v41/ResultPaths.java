package org.filadh.fiji.v41;
import java.io.*;import java.util.*;
/** Readable image folders, with disambiguation only when source stems collide. */
public final class ResultPaths {
 private final Map<String,String> names=new LinkedHashMap<String,String>();private final Set<String> used=new HashSet<String>();
 public static String stem(String name){return name.replaceFirst("(?i)(\\.ome)?\\.(tiff?|png|jpe?g|bmp|gif|nd2|czi|lif|lsm|vsi|oir|oib|ims)$","");}
 public File folder(File root,String identity,String name,int series,int count){String key=identity==null?name:identity;String allocated=names.get(key);if(allocated==null){String base=AtomicFiles.safe(stem(name));allocated=base;int n=2;while(!used.add(allocated.toLowerCase(Locale.ROOT)))allocated=base+"__"+n++;names.put(key,allocated);}File folder=new File(root,allocated);return count>1?new File(folder,String.format(Locale.ROOT,"Series_%03d",series)):folder;}
}
