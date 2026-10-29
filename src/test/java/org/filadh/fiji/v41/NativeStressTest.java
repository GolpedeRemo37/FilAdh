package org.filadh.fiji.v41;

import ij.*;import ij.process.*;import ij.io.FileSaver;
import org.filadh.fiji.*;import org.filadh.fiji.ui.*;
import org.junit.jupiter.api.*;import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import static org.junit.jupiter.api.Assertions.*;
import java.io.*;import java.nio.file.*;import java.lang.reflect.*;import java.lang.management.*;
import java.util.*;import java.util.concurrent.*;import javax.swing.*;
import com.sun.jna.*;

/** Opt-in integration tests: use real weights and native inference, not a mocked runner. */
@EnabledIfSystemProperty(named="filadh.nativeTests",matches="true")
class NativeStressTest {
    static final Path ROOT=Path.of("target/native-java"+Runtime.version().feature());
    interface Kernel extends Library{Pointer GetCurrentProcess();}
    interface Psapi extends Library{boolean GetProcessMemoryInfo(Pointer process,Pointer counters,int length);}
    static Object field(Object owner,String name)throws Exception{Field f=owner.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(owner);}
    static void field(Object owner,String name,Object value)throws Exception{Field f=owner.getClass().getDeclaredField(name);f.setAccessible(true);f.set(owner,value);}
    static void edt(Runnable action)throws Exception{SwingUtilities.invokeAndWait(action);}
    static void sample(String phase)throws Exception{
        edt(()->{});System.gc();Thread.sleep(150);edt(()->{});
        long rss=-1,privateBytes=-1;
        if(System.getProperty("os.name").startsWith("Windows")){
            try(Memory data=new Memory(80)){data.setInt(0,80);if(Native.load("psapi",Psapi.class).GetProcessMemoryInfo(Native.load("kernel32",Kernel.class).GetCurrentProcess(),data,80)){rss=data.getLong(16);privateBytes=data.getLong(72);}}
        }
        long workers=ProcessHandle.current().descendants().filter(ProcessHandle::isAlive).count();
        String line=phase+","+ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed()+","+rss+","+privateBytes+","+workers+","+ManagementFactory.getThreadMXBean().getThreadCount()+","+ReviewSession.sessionCount()+"\n";
        Files.writeString(ROOT.resolve("memory.csv"),line,StandardOpenOption.CREATE,StandardOpenOption.APPEND);System.out.print("MEMORY "+line);
        assertEquals(0,workers,"No native workers may survive a completed/stopped run");assertEquals(0,ReviewSession.sessionCount());
    }
    static ImagePlus image(String title,int size,int frames){
        ImageStack stack=new ImageStack(size,size);
        for(int t=0;t<frames;t++){ShortProcessor ip=new ShortProcessor(size,size);for(int y=0;y<size;y++)for(int x=0;x<size;x++)ip.set(x,y,(x*13+y*7+t*3)%3000);stack.addSlice(ip);}
        ImagePlus result=new ImagePlus(title,stack);result.setDimensions(1,1,frames);result.getCalibration().setUnit("micron");result.getCalibration().pixelWidth=result.getCalibration().pixelHeight=.108;return result;
    }
    static RunConfig config(ImagePlus image,String name){RunConfig c=new RunConfig();c.image=image;c.output=ROOT.resolve(name).toFile();c.faChannel=1;c.sfChannel=0;c.classify=false;c.review=false;return c;}
    static Process nativeTask(Object engine)throws Exception{
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(70);
        while(System.nanoTime()<deadline){Object runner=field(engine,"activeRunner");if(runner!=null){
            Set<?> models=(Set<?>)field(runner,"owned");
            for(Object model:models){Object loader=model.getClass().getMethod("getEngineClassLoader").invoke(model);if(loader==null)continue;Object backend=loader.getClass().getMethod("getEngineInstance").invoke(loader);Object service=field(backend,"runner");if(service==null)continue;
                Map<?,?> tasks=(Map<?,?>)field(service,"tasks");
                try{for(Object task:tasks.values()){String script=String.valueOf(task.getClass().getField("script").get(task)),status=String.valueOf(task.getClass().getField("status").get(task));if("run".equals(script)&&!Set.of("COMPLETE","COMPLETED","FAILED","CRASHED","CANCELED").contains(status)){Process process=(Process)field(service,"process");if(process!=null&&process.isAlive())return process;}}}catch(ConcurrentModificationException ignored){}
            }
        }Thread.sleep(5);}throw new AssertionError("No running native inference task observed");
    }
    static void idle(Object plugin)throws Exception{long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(60);while(System.nanoTime()<end){if(!(boolean)field(plugin,"busy")){edt(()->{});return;}Thread.sleep(20);}fail("Plugin remained busy after Stop/close");}
    @Test void stress()throws Exception{
        Files.createDirectories(ROOT);Files.writeString(ROOT.resolve("memory.csv"),"phase,heap_bytes,working_set_bytes,private_bytes,child_processes,threads,review_sessions\n");
        ImagePlus input=image("Repeated.tif",128,1);sample("baseline");
        for(int cycle=0;cycle<5;cycle++){File result=new BatchEngine(null,s->{}).run(config(input,"repeated"));assertTrue(Files.isRegularFile(result.toPath().resolve("Repeated/FA_labels.tif")));assertFalse(Files.exists(result.toPath().resolve("Repeated/Z1_T1")));sample("repeat-"+cycle);}
        for(int cycle=0;cycle<3;cycle++){
            ImagePlus large=image("Stop.tif",1024,2);BatchEngine engine=new BatchEngine(null,s->{});
            CompletableFuture<File> task=CompletableFuture.supplyAsync(()->engine.run(config(large,"stopped")));
            Process worker=nativeTask(engine);long start=System.nanoTime();engine.requestStop();File result=task.get(30,TimeUnit.SECONDS);
            assertFalse(worker.isAlive());assertTrue(Files.readString(result.toPath().resolve("run_metadata.json")).contains("\"status\":\"stopped\""));
            System.out.println("STOP_MS "+TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start));large.flush();sample("stop-"+cycle);
            new BatchEngine(null,s->{}).run(config(input,"restart"));sample("restart-"+cycle);
        }
        // Exercise real folder loading and a single model shared across several independent inputs.
        Path files=Files.createDirectories(ROOT.resolve("train"));for(int n=0;n<5;n++)assertTrue(new FileSaver(input).saveAsTiff(files.resolve("sample"+n+".tif").toString()));
        RunConfig batch=config(null,"batch");batch.input=files.toFile();File result=new BatchEngine(null,s->{}).run(batch);
        try(var entries=Files.list(result.toPath())){assertEquals(5,entries.filter(Files::isDirectory).count());}sample("five-image-train");
        for(int cycle=0;cycle<2;cycle++){
            FilAdhPlugin plugin=new FilAdhPlugin();plugin.run("");edt(()->{});field(plugin,"outputFolder",ROOT.resolve("close").toFile());field(plugin,"reviewResults",false);
            ImageSelectionPanel viewer=(ImageSelectionPanel)field(plugin,"faViewer");ImagePlus raw=image("Close.tif",1024,1);
            edt(()->{try{((JComboBox<?>)field(plugin,"sf")).setSelectedIndex(0);viewer.setImage(raw);((JButton)field(plugin,"run")).doClick();}catch(Exception e){throw new RuntimeException(e);}});
            Process worker=nativeTask(field(plugin,"activeEngine"));
            edt(()->{try{JFrame frame=(JFrame)field(plugin,"frame");frame.dispatchEvent(new java.awt.event.WindowEvent(frame,java.awt.event.WindowEvent.WINDOW_CLOSING));}catch(Exception e){throw new RuntimeException(e);}});
            idle(plugin);assertFalse(worker.isAlive());assertNull(viewer.getImage());assertFalse(((JFrame)field(plugin,"frame")).isDisplayable());raw.flush();sample("close-during-inference-"+cycle);
        }
        input.flush();assertFalse(BatchEngine.isRunning());sample("finished");
    }
    @Test void twentyImageTrain()throws Exception{
        Files.createDirectories(ROOT);ImagePlus input=image("Train.tif",128,1);
        Path files=Files.createDirectories(ROOT.resolve("twenty-inputs"));
        for(int n=0;n<20;n++)assertTrue(new FileSaver(input).saveAsTiff(files.resolve(String.format("image%02d.tif",n)).toString()));
        RunConfig batch=config(null,"twenty-outputs");batch.input=files.toFile();
        File result=new BatchEngine(null,s->{}).run(batch);
        try(var entries=Files.list(result.toPath())){assertEquals(20,entries.filter(Files::isDirectory).count());}
        try(var entries=Files.walk(result.toPath())){assertEquals(0,entries.filter(p->p.getFileName().toString().matches("Z[0-9]+_T[0-9]+")).count());}
        input.flush();sample("twenty-image-train");
    }
}
