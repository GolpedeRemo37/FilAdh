package org.filadh.fiji.v41;
import org.filadh.postprocess.ActinAngleGraphSectionDilateV3;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import static org.junit.jupiter.api.Assertions.*;
import java.net.*;import java.io.*;import java.lang.reflect.*;import java.util.*;

/** Optional migration check against the reference binary; it is never required to build FilAdh. */
@EnabledIfSystemProperty(named="filadh.referenceCore",matches=".+")
class CoreParityTest {
 @Test void postprocessingMatchesReference()throws Exception{
  String name="org.filadh.postprocess.ActinAngleGraphSectionDilateV3";
  try(URLClassLoader loader=new URLClassLoader(new URL[]{new File(System.getProperty("filadh.referenceCore")).toURI().toURL()},getClass().getClassLoader()){
   @Override protected Class<?> loadClass(String type,boolean resolve)throws ClassNotFoundException{
    if(!type.startsWith(name))return super.loadClass(type,resolve);
    synchronized(getClassLoadingLock(type)){Class<?> found=findLoadedClass(type);if(found==null)found=findClass(type);if(resolve)resolveClass(found);return found;}
   }
  }){
   Class<?> original=loader.loadClass(name),settings=loader.loadClass(name+"$Config");
   Method process=original.getMethod("process",boolean[].class,float[].class,boolean[].class,int.class,int.class,settings);
   for(int seed=0;seed<16;seed++){
    int width=96,height=128;boolean[] mask=new boolean[width*height],valid=new boolean[mask.length];float[] tangent=new float[mask.length];Random random=new Random(seed);
    for(int y=5;y<height-5;y++)for(int x=5;x<width-5;x++){int i=y*width+x;mask[i]=(x+seed)%19<3||Math.abs(x-(y/2+seed)%width)<2||random.nextDouble()<.004;tangent[i]=(float)Math.atan2(y-64,x-48);valid[i]=true;}
    var cfg=new ActinAngleGraphSectionDilateV3.Config();Object referenceCfg=settings.getConstructor().newInstance();cfg.keepCutGaps=seed%2==0;settings.getField("keepCutGaps").setBoolean(referenceCfg,cfg.keepCutGaps);
    Object expected=process.invoke(null,mask,tangent,valid,width,height,referenceCfg);
    var actual=ActinAngleGraphSectionDilateV3.process(mask,tangent,valid,width,height,cfg);
    assertArrayEquals((int[])expected.getClass().getField("labels").get(expected),actual.labels,"postprocessing seed "+seed);
   }
  }
 }
}
