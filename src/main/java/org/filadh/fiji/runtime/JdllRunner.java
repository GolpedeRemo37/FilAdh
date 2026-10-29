package org.filadh.fiji.runtime;

import ij.IJ;
import io.bioimage.modelrunner.engine.EngineInfo;
import io.bioimage.modelrunner.model.java.DLModelJava;
import io.bioimage.modelrunner.tensor.Tensor;
import java.io.File;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import net.imglib2.Cursor;
import net.imglib2.RandomAccessibleInterval;
import net.imglib2.img.array.ArrayImg;
import net.imglib2.img.array.ArrayImgs;
import net.imglib2.type.numeric.RealType;
import net.imglib2.type.numeric.real.FloatType;
import net.imglib2.view.IntervalView;
import net.imglib2.view.Views;
import org.filadh.fiji.runtime.EnginePlatform;
import org.filadh.fiji.runtime.ModelPaths;

public final class JdllRunner
implements AutoCloseable {
    private static final String ENGINE_VERSION = "2.0.0";
    private final EngineInfo engine;
    private final Map<String, DLModelJava> loadedModels = new java.util.concurrent.ConcurrentHashMap<String, DLModelJava>();

    private final java.util.Set<DLModelJava> owned=java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<DLModelJava,Boolean>());
    private volatile boolean cancelled,closed;
    public static final class Cancelled extends RuntimeException {public Cancelled(){super("Processing stopped");}}
    private void checkCancelled(){if(cancelled)throw new Cancelled();}
    public synchronized void cancel(){
        if(cancelled)return;cancelled=true;
        Thread abort=new Thread(()->{while(!closed){for(DLModelJava model:owned)try{NativeAbort.destroy(model);}catch(RuntimeException e){IJ.log("FilAdh Stop: "+e.getMessage());}try{Thread.sleep(25);}catch(InterruptedException e){return;}}},"FilAdh-native-stop");abort.setDaemon(true);abort.start();
    }
    public JdllRunner() {
        File file = JdllRunner.resolveEnginesDirectory();
        if (!file.isDirectory()) {
            throw new IllegalStateException("JDLL engines directory not found:\n" + file.getAbsolutePath() + "\n\nInstall FilAdh into Fiji with the installer for your system, or start Fiji with:\n-Dfiladh.engines=" + EnginePlatform.exampleEnginesPath());
        }
        this.engine = JdllRunner.findEngine(file);
    }

    private static EngineInfo findEngine(File file) {
        String string = file.getAbsolutePath();
        boolean bl = EnginePlatform.gpuBuildAvailable();
        RuntimeException runtimeException = null;
        for (int i = 0; i < 3; ++i) {
            try {
                EngineInfo engineInfo = i == 0 ? EngineInfo.defineCompatibleDLEngine("torchscript", ENGINE_VERSION, true, bl, string) : (i == 1 ? EngineInfo.defineCompatibleDLEngine("torchscript", ENGINE_VERSION, true, !bl, string) : EngineInfo.defineDLEngine("torchscript", ENGINE_VERSION, true, bl, string));
                if (engineInfo == null) continue;
                return engineInfo;
            }
            catch (RuntimeException runtimeException2) {
                if (runtimeException == null) {
                    runtimeException = runtimeException2;
                    continue;
                }
                runtimeException.addSuppressed(runtimeException2);
            }
        }
        throw new IllegalStateException("No TorchScript 2.0.0 JDLL engine for " + EnginePlatform.describe() + " was found in:\n" + string + "\n\nExpected the folder:\n" + EnginePlatform.engineFolder() + "\n\nRun the FilAdh installer for your system again, or see Help > Troubleshooting in the FilAdh documentation.", runtimeException);
    }

    private static File resolveEnginesDirectory() {
        String string = System.getProperty("filadh.engines");
        if (string != null && !string.trim().isEmpty()) {
            return new File(string.trim()).getAbsoluteFile();
        }
        String string2 = IJ.getDirectory((String)"imagej");
        return string2 != null && !string2.trim().isEmpty() ? new File(string2, "engines").getAbsoluteFile() : new File("engines").getAbsoluteFile();
    }

    public Tensor buildTensor(String string, float[][] fArray, int n, int n2) {
        checkCancelled();
        if (string != null && !string.trim().isEmpty()) {
            if (fArray != null && fArray.length != 0) {
                if (n > 0 && n2 > 0) {
                    Object object;
                    float[] fArray2;
                    int n3;
                    try {
                        n3 = Math.multiplyExact(n, n2);
                    }
                    catch (ArithmeticException arithmeticException) {
                        throw new IllegalArgumentException("Padded dimensions are too large", arithmeticException);
                    }
                    try {
                        fArray2 = new float[Math.multiplyExact(n3, fArray.length)];
                    }
                    catch (ArithmeticException arithmeticException) {
                        throw new IllegalArgumentException("Input tensor is too large", arithmeticException);
                    }
                    for (int i = 0; i < fArray.length; ++i) {
                        object = fArray[i];
                        if (object == null) {
                            throw new IllegalArgumentException("Input channel " + i + " is null");
                        }
                        if (((float[])object).length != n3) {
                            throw new IllegalArgumentException("Input channel " + i + " contains " + ((float[])object).length + " values, expected " + n3);
                        }
                        System.arraycopy(object, 0, fArray2, i * n3, n3);
                    }
                    ArrayImg arrayImg = ArrayImgs.floats((float[])fArray2, (long[])new long[]{n, n2, fArray.length, 1L});
                    object = Views.permute((RandomAccessibleInterval)arrayImg, (int)0, (int)3);
                    object = Views.permute((RandomAccessibleInterval)object, (int)1, (int)2);
                    return Tensor.build((String)string, (String)"bcyx", (RandomAccessibleInterval)object);
                }
                throw new IllegalArgumentException("Padded dimensions must be positive");
            }
            throw new IllegalArgumentException("At least one input channel is required");
        }
        throw new IllegalArgumentException("Tensor name cannot be empty");
    }

    public Tensor run(String string, String string2, Tensor tensor, int n, int n2, int n3) {
        checkCancelled();
        if (tensor == null) {
            throw new IllegalArgumentException(string2 + " input tensor is null");
        }
        if (n <= 0) {
            throw new IllegalArgumentException("Output channel count must be positive");
        }
        if (n2 > 0 && n3 > 0) {
            File file = ModelPaths.require(string, string2);
            String string3 = file.getAbsolutePath();
            DLModelJava dLModelJava = this.loadedModels.get(string3);
            if (dLModelJava == null) {
                dLModelJava = this.loadModel(file, string2);
            }
            checkCancelled();
            Tensor outputTensor = null;
            ClassLoader caller=Thread.currentThread().getContextClassLoader();
            try {
                Tensor tensor2 = Tensor.buildBlankTensor("output", "bcyx", new long[]{1L, n, n3, n2}, new FloatType());
                outputTensor = tensor2;
                dLModelJava.run(Arrays.asList(tensor), Arrays.asList(tensor2));
                checkCancelled();
                return tensor2;
            }
            catch (Exception exception) {
                JdllRunner.safeClose(outputTensor);
                checkCancelled();
                throw new IllegalStateException(string2 + " JDLL inference failed for model:\n" + string3, exception);
            } finally {Thread.currentThread().setContextClassLoader(caller);}
        }
        throw new IllegalArgumentException("Output dimensions must be positive");
    }

    private DLModelJava loadModel(File file, String string) {
        String string2 = file.getAbsolutePath();
        DLModelJava dLModelJava = null;
        ClassLoader caller=Thread.currentThread().getContextClassLoader();
        try {
            dLModelJava = DLModelJava.createModel((String)file.getParent(), (String)string2, (EngineInfo)this.engine);
            owned.add(dLModelJava);checkCancelled();
            dLModelJava.loadModel();checkCancelled();
            this.loadedModels.put(string2, dLModelJava);
            return dLModelJava;
        }
        catch (Exception exception) {
            if (dLModelJava != null && !cancelled) {
                try {
                    dLModelJava.close();
                }
                catch (Exception exception2) {
                    // empty catch block
                }
            }
            checkCancelled();
            throw new IllegalStateException(string + " JDLL model loading failed:\n" + string2, exception);
        } finally {Thread.currentThread().setContextClassLoader(caller);}
    }

    public float[] channel(Tensor tensor, int n, int n2, int n3, int n4, int n5) {
        checkCancelled();
        if (tensor == null) {
            throw new IllegalArgumentException("Output tensor is null");
        }
        if (n < 0) {
            throw new IllegalArgumentException("Channel index cannot be negative");
        }
        if (n2 > 0 && n3 > 0) {
            if (n4 > 0 && n5 > 0) {
                if (n4 <= n2 && n5 <= n3) {
                    IntervalView intervalView = Views.permute((RandomAccessibleInterval)Views.hyperSlice((RandomAccessibleInterval)Views.hyperSlice((RandomAccessibleInterval)tensor.getData(), (int)0, (long)0L), (int)0, (long)n), (int)0, (int)1);
                    Cursor cursor = Views.flatIterable((RandomAccessibleInterval)intervalView).cursor();
                    int n6 = n2 * n3;
                    float[] fArray = new float[n6];
                    int n7 = 0;
                    while (cursor.hasNext()) {
                        if((n7&65535)==0)checkCancelled();
                        if (n7 >= fArray.length) {
                            throw new IllegalStateException("Tensor contains more values than expected");
                        }
                        Object object = cursor.next();
                        if (!(object instanceof FloatType)) {
                            throw new IllegalStateException("Unexpected tensor value type: " + object.getClass().getName());
                        }
                        fArray[n7++] = ((FloatType)object).get();
                    }
                    if (n7 != fArray.length) {
                        throw new IllegalStateException("Tensor contains " + n7 + " values, expected " + fArray.length);
                    }
                    float[] fArray2 = new float[n4 * n5];
                    for (int i = 0; i < n5; ++i) {
                        System.arraycopy(fArray, i * n2, fArray2, i * n4, n4);
                    }
                    return fArray2;
                }
                throw new IllegalArgumentException("Crop dimensions " + n4 + "x" + n5 + " exceed padded dimensions " + n2 + "x" + n3);
            }
            throw new IllegalArgumentException("Output dimensions must be positive");
        }
        throw new IllegalArgumentException("Padded dimensions must be positive");
    }

    public static void safeClose(Tensor tensor) {
        if (tensor != null) {
            try {
                tensor.close();
            }
            catch (Exception exception) {
                // empty catch block
            }
        }
    }

    @Override public void close() {
        ClassLoader caller=Thread.currentThread().getContextClassLoader();
        try {
            for(DLModelJava model:owned){
                if(cancelled){
                    try{NativeAbort.destroy(model);}catch(RuntimeException e){IJ.log("FilAdh Stop: "+e.getMessage());}
                    NativeAbort.releaseMemory(model);
                }else try{model.close();}catch(RuntimeException e){IJ.log("FilAdh model close: "+e);try{NativeAbort.destroy(model);}catch(RuntimeException ignored){}NativeAbort.releaseMemory(model);}
            }
        } finally {closed=true;loadedModels.clear();owned.clear();Thread.currentThread().setContextClassLoader(caller);}
    }
}
