package org.filadh.fiji.v41;

import ij.ImagePlus;
import ij.CompositeImage;
import ij.io.FileSaver;
import ij.io.RoiEncoder;
import ij.gui.Roi;
import ij.gui.Overlay;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import org.filadh.fiji.results.MeasurementTable;

public final class AtomicFiles {
    private AtomicFiles() {}
    /** Roi.clone shares its Properties map; use Fiji's encoder/decoder at mutable boundaries. */
    public static Roi copyRoi(Roi roi){return ij.io.RoiDecoder.openFromByteArray(RoiEncoder.saveAsByteArray(roi));}
    public static void commit(Path tmp, Path dest) throws IOException {
        for(int attempt=0;;attempt++) {
            try {
                try { Files.move(tmp,dest,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
                catch (AtomicMoveNotSupportedException e) { Files.move(tmp,dest,StandardCopyOption.REPLACE_EXISTING); }
                return;
            } catch(FileSystemException busy) {
                // Windows readers/indexers can briefly deny replacement; retain the temp until retry.
                if(attempt>=5)throw busy;
                try {Thread.sleep(40L*(attempt+1));}
                catch(InterruptedException interrupted){Thread.currentThread().interrupt();InterruptedIOException error=new InterruptedIOException("Interrupted while saving "+dest);error.initCause(busy);throw error;}
            }
        }
    }
    public static void text(File dest, String text) {
        try {
            dest.getParentFile().mkdirs();
            Path tmp = Files.createTempFile(dest.getParentFile().toPath(),".filadh-",".tmp");
            try { Files.write(tmp,text.getBytes(StandardCharsets.UTF_8)); commit(tmp,dest.toPath()); }
            finally { Files.deleteIfExists(tmp); }
        } catch (IOException e) { throw new IllegalStateException("Cannot save "+dest,e); }
    }
    public static void tiff(ImagePlus image, File dest) {
        tiff(image,dest,image.getOverlay());
    }
    public static void tiff(ImagePlus image,File dest,Overlay rois) {
        // Own the stack container and FileInfo: disposing a TIFF view must never clear
        // the live source stack or redirect a virtual reader to the temporary export.
        ij.ImageStack sourceStack=image.getStack(),exportStack=new ij.ImageStack(image.getWidth(),image.getHeight());
        for(int slice=1;slice<=sourceStack.getSize();slice++)exportStack.addSlice(sourceStack.getSliceLabel(slice),sourceStack.getProcessor(slice));
        ImagePlus export=new ImagePlus(image.getTitle(),exportStack);export.setDimensions(image.getNChannels(),image.getNSlices(),image.getNFrames());export.setOpenAsHyperStack(image.getOpenAsHyperStack());export.setCalibration(image.getCalibration().copy());
        ImagePlus metadataView=export;
        if(image instanceof CompositeImage){CompositeImage composite=new CompositeImage(export,((CompositeImage)image).getMode());composite.copyLuts(image);export=composite;}
        export.setPositionWithoutUpdate(image.getC(),image.getZ(),image.getT());export.setDisplayRange(image.getDisplayRangeMin(),image.getDisplayRangeMax());
        export.getProcessor();export.setCalibration(image.getCalibration().copy());
        if(image.getPropertiesAsArray()!=null)export.setProperties(image.getPropertiesAsArray());if(image.getProperty("Info")!=null)export.setProperty("Info",image.getProperty("Info"));
        if(rois!=null){Overlay overlay=new Overlay();for(Roi r:rois)if(r.getProperty("FilAdh.Highlight")==null)overlay.add((Roi)r.clone());overlay.selectable(false);overlay.setDraggable(false);export.setOverlay(overlay);}else export.setOverlay(null);
        try {
            dest.getParentFile().mkdirs();
            Path tmp=Files.createTempFile(dest.getParentFile().toPath(),".filadh-",".tif");
            try {
                FileSaver saver=new FileSaver(export);
                boolean ok=export.getStackSize()>1 ? saver.saveAsTiffStack(tmp.toString()) : saver.saveAsTiff(tmp.toString());
                if (!ok) throw new IOException("ImageJ TIFF saver failed");
                commit(tmp,dest.toPath());
            } finally { Files.deleteIfExists(tmp); }
        } catch(IOException e) { throw new IllegalStateException("Cannot save "+dest,e); }
        finally {export.flush();if(metadataView!=export)metadataView.flush();}
    }
    public static void csv(MeasurementTable table, Collection<String> columns, File dest) {
        MeasurementTable selected=table.selectColumns(columns);
        if (selected==null) return;
        try {
            dest.getParentFile().mkdirs();
            Path tmp=Files.createTempFile(dest.getParentFile().toPath(),".filadh-",".csv");
            try { selected.saveCsv(tmp.toFile()); commit(tmp,dest.toPath()); }
            finally { Files.deleteIfExists(tmp); }
        } catch(IOException e) { throw new IllegalStateException("Cannot save "+dest,e); }
    }
    public static void rois(Collection<Roi> rois,File dest) {
        try {
            dest.getParentFile().mkdirs();
            Path tmp=Files.createTempFile(dest.getParentFile().toPath(),".filadh-",".zip");
            try {
                try(ZipOutputStream zip=new ZipOutputStream(Files.newOutputStream(tmp))) {
                    for(Roi r:rois) {
                        zip.putNextEntry(new ZipEntry(r.getName()+".roi"));
                        zip.write(RoiEncoder.saveAsByteArray(r)); zip.closeEntry();
                    }
                }
                commit(tmp,dest.toPath());
            } finally { Files.deleteIfExists(tmp); }
        } catch(IOException e) { throw new IllegalStateException("Cannot save "+dest,e); }
    }
    public static String quote(String s) {
        if(s==null) return "null";
        return "\""+s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","\\r").replace("\t","\\t")+"\"";
    }
    public static String safe(String s) { return s.replaceAll("[^a-zA-Z0-9._-]","_"); }
}
