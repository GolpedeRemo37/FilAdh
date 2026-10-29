package org.filadh.fiji.runtime;
import java.lang.reflect.*;import java.io.*;import io.bioimage.modelrunner.model.java.DLModelJava;
/** Adapter for shipped JDLL/Appose versions, which expose no public abort API.
 * Terminates only the Process owned by this model, never Fiji or unrelated jobs. */
final class NativeAbort {
 private NativeAbort(){}
 private static Object field(Object o,String name)throws ReflectiveOperationException{Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
 static void destroy(DLModelJava model){try{Object engine=model.getEngineClassLoader().getEngineInstance();Object service=field(engine,"runner");if(service==null)return;Process process=(Process)field(service,"process");if(process!=null&&process.isAlive())process.destroyForcibly();}catch(ReflectiveOperationException e){throw new IllegalStateException("This JDLL engine does not support immediate Stop. Use the FilAdh bundled engine.",e);}}
 static void releaseMemory(DLModelJava model){try{Object engine=model.getEngineClassLoader().getEngineInstance();for(String name:new String[]{"shmaInputList","shmaOutputList"}){Object list=field(engine,name);if(list instanceof Iterable)for(Object memory:(Iterable<?>)list)if(memory instanceof Closeable)try{((Closeable)memory).close();}catch(IOException ignored){}}}catch(ReflectiveOperationException e){ij.IJ.log("FilAdh: could not release cancelled engine memory: "+e);}}
}
