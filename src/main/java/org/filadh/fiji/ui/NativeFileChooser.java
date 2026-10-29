package org.filadh.fiji.ui;

import java.awt.Component;
import java.awt.Dialog;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.Window;
import java.io.File;
import java.io.FilenameFilter;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;

public final class NativeFileChooser {
    private static File lastDirectory = new File(System.getProperty("user.home", "."));

    private NativeFileChooser() {
    }

    public static File choose(Component component, String string, String ... stringArray) {
        File file = NativeFileChooser.chooseWithAwt(component, string, stringArray);
        NativeFileChooser.rememberDirectory(file);
        return file;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    private static File chooseWithWindowsExplorer(final String string, final String ... stringArray) {
        try {
            Class<?> clazz = Class.forName("javafx.embed.swing.JFXPanel");
            clazz.newInstance();
            final AtomicReference atomicReference = new AtomicReference();
            final AtomicReference atomicReference2 = new AtomicReference();
            final CountDownLatch countDownLatch = new CountDownLatch(1);
            Class<?> clazz2 = Class.forName("javafx.application.Platform");
            Method method = clazz2.getMethod("runLater", Runnable.class);
            method.invoke(null, new Runnable(){

                /*
                 * WARNING - Removed try catching itself - possible behaviour change.
                 */
                @Override
                public void run() {
                    try {
                        Class<?> clazz;
                        Object object;
                        List list;
                        Class<?> clazz2 = Class.forName("javafx.stage.FileChooser");
                        Object obj = clazz2.newInstance();
                        clazz2.getMethod("setTitle", String.class).invoke(obj, string);
                        File file = lastDirectory;
                        if (file != null && file.isDirectory()) {
                            clazz2.getMethod("setInitialDirectory", File.class).invoke(obj, file);
                        }
                        if (!(list = NativeFileChooser.extensionPatterns(stringArray)).isEmpty()) {
                            Class<?> clazz3 = Class.forName("javafx.stage.FileChooser$ExtensionFilter");
                            Constructor<?> constructor = clazz3.getConstructor(String.class, String[].class);
                            Object obj2 = constructor.newInstance("Microscopy images", list.toArray(new String[list.size()]));
                            Object object2 = clazz2.getMethod("getExtensionFilters", new Class[0]).invoke(obj, new Object[0]);
                            ((List)object2).add(obj2);
                        }
                        if ((object = clazz2.getMethod("showOpenDialog", clazz = Class.forName("javafx.stage.Window")).invoke(obj, new Object[]{null})) instanceof File) {
                            atomicReference.set((File)object);
                        }
                    }
                    catch (Throwable throwable) {
                        atomicReference2.set(throwable);
                    }
                    finally {
                        countDownLatch.countDown();
                    }
                }
            });
            countDownLatch.await();
            if (atomicReference2.get() != null) {
                return NativeFileChooser.chooseWithAwt(null, string, stringArray);
            }
            return (File)atomicReference.get();
        }
        catch (Throwable throwable) {
            return NativeFileChooser.chooseWithAwt(null, string, stringArray);
        }
    }

    private static List<String> extensionPatterns(String ... stringArray) {
        ArrayList<String> arrayList = new ArrayList<String>();
        if (stringArray == null) {
            return arrayList;
        }
        for (String string : stringArray) {
            if (string == null) continue;
            String string2 = string.trim();
            while (string2.startsWith(".")) {
                string2 = string2.substring(1);
            }
            if (string2.isEmpty()) continue;
            arrayList.add("*." + string2);
        }
        return arrayList;
    }

    private static void rememberDirectory(File file) {
        File file2 = file == null ? null : file.getParentFile();
        File file3 = file2;
        if (file2 != null && file2.isDirectory()) {
            lastDirectory = file2;
        }
    }

    private static File chooseWithAwt(Component component, String string, String ... stringArray) {
        String string22;
        final HashSet<String> hashSet = new HashSet<String>();
        if (stringArray != null) {
            for (String extension : stringArray) {
                if (extension == null) continue;
                hashSet.add(extension.toLowerCase(Locale.ROOT));
            }
        }
        Window window = component == null ? null : SwingUtilities.getWindowAncestor(component);
        Window window2 = window;
        FileDialog fileDialog = window instanceof Dialog ? new FileDialog((Dialog)window, string, 0) : new FileDialog(window instanceof Frame ? (Frame)window : null, string, 0);
        fileDialog.setFilenameFilter(new FilenameFilter(){

            @Override
            public boolean accept(File file, String string) {
                if (string == null || hashSet.isEmpty()) {
                    return true;
                }
                File file2 = new File(file, string);
                if (file2.isDirectory()) {
                    return true;
                }
                String string2 = string.toLowerCase(Locale.ROOT);
                for (String string3 : hashSet) {
                    if (!string2.endsWith("." + string3) && !string2.endsWith(string3)) continue;
                    return true;
                }
                return false;
            }
        });
        if (lastDirectory != null && lastDirectory.isDirectory()) {
            fileDialog.setDirectory(lastDirectory.getAbsolutePath());
        }
        fileDialog.setVisible(true);
        String string3 = fileDialog.getFile();
        string22 = fileDialog.getDirectory();
        fileDialog.dispose();
        if (string3 == null || string22 == null) {
            return null;
        }
        return new File(string22, string3);
    }
}

