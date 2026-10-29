package org.filadh.fiji.runtime;

import ij.IJ;
import java.io.File;
import java.net.URISyntaxException;
import java.util.ArrayList;

public final class ModelPaths {
    private static final String MODEL_FOLDER = "FilAdhExact";

    private ModelPaths() {
    }

    public static File resolve(String fileName) {
        String imagej;
        if (fileName == null || fileName.trim().isEmpty()) {
            throw new IllegalArgumentException("Model file name cannot be empty");
        }
        ArrayList<File> candidates = new ArrayList<File>();
        String configured = System.getProperty("filadh.models");
        if (configured != null && !configured.trim().isEmpty()) {
            candidates.add(new File(configured.trim(), fileName));
        }
        if ((imagej = IJ.getDirectory((String)"imagej")) != null && !imagej.trim().isEmpty()) {
            candidates.add(new File(new File(imagej, "models" + File.separator + MODEL_FOLDER), fileName));
        }
        candidates.add(new File(new File("models", MODEL_FOLDER), fileName));
        try {
            File parent;
            File codeLocation = new File(ModelPaths.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            File file = parent = codeLocation.isDirectory() ? codeLocation : codeLocation.getParentFile();
            if (parent != null) {
                candidates.add(new File(new File(parent, "models" + File.separator + MODEL_FOLDER), fileName));
                File parentParent = parent.getParentFile();
                if (parentParent != null) {
                    candidates.add(new File(new File(parentParent, "models" + File.separator + MODEL_FOLDER), fileName));
                }
            }
        }
        catch (URISyntaxException uRISyntaxException) {
            // empty catch block
        }
        for (File candidate : candidates) {
            if (!candidate.isFile()) continue;
            return candidate.getAbsoluteFile();
        }
        return ((File)candidates.get(0)).getAbsoluteFile();
    }

    public static File require(String fileName, String label) {
        File file = ModelPaths.resolve(fileName);
        if (!file.isFile()) {
            throw new IllegalStateException(label + " model not found:\n" + file.getAbsolutePath() + "\n\nRun the program with:\n-Dfiladh.models=C:\\path\\to\\models\\FilAdhExact");
        }
        return file;
    }
}

