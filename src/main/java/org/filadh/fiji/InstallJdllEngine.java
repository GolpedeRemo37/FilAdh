package org.filadh.fiji;

import io.bioimage.modelrunner.engine.installation.EngineInstall;
import java.io.File;
import org.filadh.fiji.runtime.EnginePlatform;

public final class InstallJdllEngine {
    private static final String FRAMEWORK = "torchscript";
    private static final String VERSION = "2.0.0";

    private InstallJdllEngine() {
    }

    public static void main(String[] stringArray) {
        File file = InstallJdllEngine.resolveEnginesDirectory();
        InstallJdllEngine.createDirectoryIfNecessary(file);
        System.out.println();
        System.out.println("============================================");
        System.out.println("Installing JDLL engine");
        System.out.println("============================================");
        System.out.println();
        System.out.println("Framework:   torchscript");
        System.out.println("Version:     2.0.0");
        boolean bl = EnginePlatform.gpuBuildAvailable();
        System.out.println("Platform:    " + EnginePlatform.describe());
        System.out.println("Folder:      " + EnginePlatform.engineFolder());
        System.out.println("CPU support: true");
        System.out.println("GPU support: " + bl);
        System.out.println("Destination:");
        System.out.println(file.getAbsolutePath());
        System.out.println();
        System.out.println("The engine download may be large.");
        System.out.println();
        try {
            EngineInstall.installEngineWithArgsInDir((String)FRAMEWORK, (String)VERSION, (boolean)true, (boolean)bl, (String)file.getAbsolutePath());
        }
        catch (Exception exception) {
            throw new IllegalStateException("Could not install JDLL torchscript 2.0.0 engine into:\n" + file.getAbsolutePath(), exception);
        }
        InstallJdllEngine.verifyInstallationDirectory(file);
        System.out.println();
        System.out.println("============================================");
        System.out.println("JDLL ENGINE INSTALLATION FINISHED");
        System.out.println("============================================");
        System.out.println();
        System.out.println("Installed in:");
        System.out.println(file.getAbsolutePath());
        System.out.println();
        System.out.println("Files found: " + InstallJdllEngine.countFilesRecursively(file));
        System.out.println();
    }

    private static File resolveEnginesDirectory() {
        String string = System.getProperty("filadh.engines");
        return string != null && !string.trim().isEmpty() ? new File(string.trim()).getAbsoluteFile() : new File("engines").getAbsoluteFile();
    }

    private static void createDirectoryIfNecessary(File file) {
        if (file.exists()) {
            if (!file.isDirectory()) {
                throw new IllegalStateException("The JDLL engines path exists but is not a directory:\n" + file.getAbsolutePath());
            }
        } else if (!file.mkdirs()) {
            throw new IllegalStateException("Could not create JDLL engines directory:\n" + file.getAbsolutePath());
        }
    }

    private static void verifyInstallationDirectory(File file) {
        if (!file.isDirectory()) {
            throw new IllegalStateException("JDLL engine directory disappeared during installation:\n" + file.getAbsolutePath());
        }
        long l = InstallJdllEngine.countFilesRecursively(file);
        if (l == 0L) {
            throw new IllegalStateException("JDLL completed without throwing an exception, but the engine directory is empty:\n" + file.getAbsolutePath());
        }
    }

    private static long countFilesRecursively(File file) {
        File[] fileArray = file.listFiles();
        if (fileArray == null) {
            return 0L;
        }
        long l = 0L;
        for (File file2 : fileArray) {
            if (file2.isFile()) {
                ++l;
                continue;
            }
            if (!file2.isDirectory()) continue;
            l += InstallJdllEngine.countFilesRecursively(file2);
        }
        return l;
    }
}

