import java.nio.file.*;
import java.util.*;
import net.imagej.updater.*;
public class VerifyInstalledIndex {
 public static void main(String[] args)throws Exception{
  Path root=Path.of(args[0]);FilesCollection files=new FilesCollection(root.toFile());files.read();files.setActivePlatforms(files.platform());
  List<String> paths=new ArrayList<>();for(String prefix:List.of("models/FilAdhExact","engines"))try(var walk=Files.walk(root.resolve(prefix))){walk.filter(Files::isRegularFile).forEach(p->paths.add(root.relativize(p).toString().replace('\\','/')));}
  paths.add("plugins/FilAdh_Fiji.jar");for(String name:List.of("dl-modelrunner-0.6.2.jar","msgpack-core-0.9.5.jar","jackson-dataformat-msgpack-0.9.5.jar"))paths.add("jars/"+name);
  new Checksummer(files,null).updateFromLocal(paths);
  for(String path:paths){FileObject file=files.get(path);if(file==null||file.getStatus()!=FileObject.Status.INSTALLED)throw new AssertionError("Updater reports "+path+": "+(file==null?"unregistered":file.getStatus()));}
  System.out.println("INSTALLED_UPDATER_RESCAN_OK updater="+FilesCollection.class.getPackage().getImplementationVersion()+" files="+paths.size());
 }
}
