package org.filadh.fiji.runtime;

import java.util.Locale;

public final class EnginePlatform {
    private EnginePlatform() {
    }

    public static String os() {
        String string = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (string.contains("win")) {
            return "windows";
        }
        if (string.contains("mac") || string.contains("darwin")) {
            return "macosx";
        }
        return "linux";
    }

    public static String arch() {
        String string = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        return string.contains("aarch64") || string.contains("arm64") ? "arm64" : "x86_64";
    }

    public static boolean gpuBuildAvailable() {
        return !EnginePlatform.os().equals("macosx") && EnginePlatform.arch().equals("x86_64");
    }

    public static String engineFolder() {
        return "pytorch-2.0.0-2.0.0-" + EnginePlatform.os() + "-" + EnginePlatform.arch() + (EnginePlatform.gpuBuildAvailable() ? "-cpu-gpu" : "-cpu");
    }

    public static String describe() {
        String string = EnginePlatform.os().equals("macosx") ? "macOS" : (EnginePlatform.os().equals("windows") ? "Windows" : "Linux");
        return string + " " + EnginePlatform.arch();
    }

    public static String exampleEnginesPath() {
        switch (EnginePlatform.os()) {
            case "windows": {
                return "C:\\Fiji.app\\engines";
            }
            case "macosx": {
                return "/Applications/Fiji.app/engines";
            }
        }
        return "/home/<user>/Fiji.app/engines";
    }
}

