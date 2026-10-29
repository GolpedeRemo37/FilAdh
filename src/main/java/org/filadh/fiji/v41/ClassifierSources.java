package org.filadh.fiji.v41;

import java.io.File;
import java.util.*;

/** A finite collection of selected files and the files directly inside selected folders. */
public final class ClassifierSources {
    private ClassifierSources() {}
    /** Class-colour exports are not instance masks; use their recorded object labels. */
    public static List<File> filamentMasks(List<File> selected) {
        LinkedHashSet<File> resolved=new LinkedHashSet<>();
        for(File file:selected){
            if(file.getName().equalsIgnoreCase("SF_classes.tif")){
                OutputBundle.Entry entry=OutputBundle.forFile(new File(file.getParentFile(),"SF_labels.tif"));
                if(entry==null||entry.files[1]==null||!entry.files[1].isFile())
                    throw new IllegalArgumentException("SF_classes.tif contains class colours, not individual filament IDs. Load SF_labels.tif in the Filament masks viewer.");
                file=entry.files[1];
            }
            resolved.add(file);
        }
        return Collections.unmodifiableList(new ArrayList<>(resolved));
    }
    public static List<File> expand(List<File> selected) {
        Map<String,File> unique=new LinkedHashMap<String,File>();
        for(File item:selected) {
            if(item==null)continue;
            if(item.isDirectory()) {
                File[] files=item.listFiles(f->f.isFile()&&supported(f));
                if(files==null)throw new IllegalArgumentException("Cannot read folder: "+item);
                Arrays.sort(files,Comparator.comparing(File::getName).thenComparing(File::getAbsolutePath));
                for(File file:files)add(unique,file);
            } else if(item.isFile()&&supported(item)) add(unique,item);
            else throw new IllegalArgumentException("Choose a supported microscopy image or a folder: "+item);
        }
        if(unique.isEmpty())throw new IllegalArgumentException("No microscopy images were found in this selection.");
        List<File> files=new ArrayList<File>(unique.values());
        return Collections.unmodifiableList(files);
    }
    public static boolean supported(File file){String name=file.getName().toLowerCase(Locale.ROOT);return BatchEngine.supported(file)||name.endsWith(".png")||name.endsWith(".bmp")||name.endsWith(".jpg")||name.endsWith(".jpeg")||name.endsWith(".gif");}
    private static void add(Map<String,File> files,File file) {
        File absolute=file.getAbsoluteFile().toPath().normalize().toFile();
        files.put(absolute.getPath(),absolute);
    }
}
