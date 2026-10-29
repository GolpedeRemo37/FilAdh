package org.filadh.fiji.io;

import ij.ImagePlus;
import ij.gui.Roi;
import ij.io.FileSaver;
import ij.io.RoiEncoder;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.filadh.fiji.domain.PipelineResults;
import org.filadh.fiji.domain.PipelineSettings;
import org.filadh.fiji.results.MeasurementTable;

public final class ResultSaver {
    private ResultSaver() {
    }

    public static void saveFocal(PipelineResults.Focal focal, File file, String string, PipelineSettings pipelineSettings) {
        if (focal == null) {
            return;
        }
        File file2 = new File(file, "FAs");
        ResultSaver.saveTiff(focal.labeledImage, file2, string + "_labelled_FAs.tif");
        if (focal.roiImage != null) {
            ResultSaver.saveTiff(focal.roiImage, file2, string + "_FA_ROI_view.tif");
        }
        ResultSaver.saveTable(focal.measurements, file2, string + "_FA_measurements.csv", pipelineSettings);
        ResultSaver.saveRois(focal.rois, file2, string + "_FA_ROIs.zip");
    }

    public static void saveFilaments(PipelineResults.Filaments filaments, File file, String string, PipelineSettings pipelineSettings) {
        if (filaments == null) {
            return;
        }
        File file2 = new File(file, "SFs");
        ResultSaver.saveTiff(filaments.labeledImage, file2, string + "_labelled_SFs.tif");
        if (filaments.roiImage != null) {
            ResultSaver.saveTiff(filaments.roiImage, file2, string + "_SF_ROI_view.tif");
        }
        ResultSaver.saveTable(filaments.measurements, file2, string + "_SF_measurements.csv", pipelineSettings);
        ResultSaver.saveRois(filaments.rois, file2, string + "_SF_ROIs.zip");
    }

    public static void saveClassification(PipelineResults.Classification classification, File file, String string, PipelineSettings pipelineSettings) {
        if (classification == null) {
            return;
        }
        File file2 = new File(file, "Classification");
        ResultSaver.saveTiff(classification.image, file2, string + "_classified_SFs.tif");
        ResultSaver.saveTable(classification.measurements, file2, string + "_SF_classification.csv", pipelineSettings);
        ResultSaver.saveRois(classification.rois, file2, string + "_SF_classification_ROIs.zip");
        if (pipelineSettings != null && pipelineSettings.selectedMeasurementColumns != null && !pipelineSettings.selectedMeasurementColumns.isEmpty()) {
            ResultSaver.saveClassLegend(file2);
        }
    }

    public static void closeFocal(PipelineResults.Focal focal) {
        if (focal == null) {
            return;
        }
        ResultSaver.close(focal.labeledImage);
        ResultSaver.close(focal.roiImage);
        ResultSaver.close(focal.binaryMask);
        ResultSaver.close(focal.probability);
        ResultSaver.close(focal.enhanced);
    }

    public static void closeFilaments(PipelineResults.Filaments filaments) {
        if (filaments == null) {
            return;
        }
        ResultSaver.close(filaments.labeledImage);
        ResultSaver.close(filaments.roiImage);
        ResultSaver.close(filaments.binaryMask);
        ResultSaver.close(filaments.probability);
        ResultSaver.close(filaments.orientation);
    }

    public static void closeClassification(PipelineResults.Classification classification) {
        if (classification == null) {
            return;
        }
        ResultSaver.close(classification.image);
    }

    public static void close(ImagePlus imagePlus) {
        if (imagePlus == null) {
            return;
        }
        imagePlus.changes = false;
        imagePlus.close();
    }

    public static void saveTiff(ImagePlus imagePlus, File file, String string) {
        if (imagePlus == null) {
            throw new IllegalArgumentException("Cannot save a null image");
        }
        if (!file.exists() && !file.mkdirs()) {
            throw new IllegalStateException("Could not create output directory:\n" + file.getAbsolutePath());
        }
        File file2 = new File(file, ResultSaver.sanitize(string));
        boolean bl = new FileSaver(imagePlus).saveAsTiff(file2.getAbsolutePath());
        if (!bl) {
            throw new IllegalStateException("Could not save TIFF:\n" + file2.getAbsolutePath());
        }
    }

    public static File csvFile(File file, String string) {
        return new File(file, ResultSaver.sanitize(string));
    }

    private static void saveTable(MeasurementTable measurementTable, File file, String string, PipelineSettings pipelineSettings) {
        if (measurementTable == null) {
            return;
        }
        File file2 = ResultSaver.csvFile(file, string);
        MeasurementTable measurementTable2 = measurementTable.selectColumns(pipelineSettings == null ? null : pipelineSettings.selectedMeasurementColumns);
        if (measurementTable2 != null) {
            measurementTable2.saveCsv(file2);
        } else if (file2.exists() && !file2.delete()) {
            throw new IllegalStateException("CSV output is disabled, but a stale CSV could not be removed:\n" + file2.getAbsolutePath());
        }
    }

    public static void saveSelectedTable(MeasurementTable measurementTable, File file, PipelineSettings pipelineSettings) {
        if (measurementTable == null || file == null || pipelineSettings == null) {
            return;
        }
        MeasurementTable measurementTable2 = measurementTable.selectColumns(pipelineSettings.selectedMeasurementColumns);
        if (measurementTable2 != null) {
            measurementTable2.saveCsv(file);
        }
    }

    public static void saveRois(Roi[] roiArray, File file, String string) {
        File file2 = new File(file, ResultSaver.sanitize(string));
        if (roiArray == null || roiArray.length == 0) {
            if (file2.exists() && !file2.delete()) {
                throw new IllegalStateException("No ROIs remain, but the stale ROI set could not be removed:\n" + file2.getAbsolutePath());
            }
            return;
        }
        if (!file.exists() && !file.mkdirs()) {
            throw new IllegalStateException("Could not create ROI directory:\n" + file.getAbsolutePath());
        }
        HashSet<String> hashSet = new HashSet<String>();
        try (ZipOutputStream zipOutputStream = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(file2)));){
            for (int i = 0; i < roiArray.length; ++i) {
                Roi roi = roiArray[i];
                if (roi == null) continue;
                String string2 = ResultSaver.sanitize(roi.getName());
                if (string2.toLowerCase().endsWith(".roi")) {
                    string2 = string2.substring(0, string2.length() - 4);
                }
                if (string2.isEmpty()) {
                    string2 = String.format("ROI_%05d", i + 1);
                }
                String string3 = string2 + ".roi";
                int n = 2;
                while (!hashSet.add(string3)) {
                    string3 = string2 + "_" + n++ + ".roi";
                }
                zipOutputStream.putNextEntry(new ZipEntry(string3));
                new RoiEncoder((OutputStream)zipOutputStream).write(roi);
                zipOutputStream.closeEntry();
            }
        }
        catch (IOException iOException) {
            throw new IllegalStateException("Could not save ROI set:\n" + file2.getAbsolutePath(), iOException);
        }
    }

    private static void saveClassLegend(File file) {
        MeasurementTable measurementTable = new MeasurementTable("Class_ID", "Class_Label", "Class_Color", "Description");
        measurementTable.addRow(0, "Background", "black", "Not assigned to a filament class");
        measurementTable.addRow(1, "Dorsal", "cyan", "Dorsal stress fibre");
        measurementTable.addRow(2, "Ventral", "magenta", "Ventral stress fibre");
        measurementTable.addRow(3, "Peripheral", "yellow", "Peripheral stress fibre");
        measurementTable.saveCsv(new File(file, "FilAdh_class_legend.csv"));
    }

    public static String sanitize(String string) {
        if (string == null || string.trim().isEmpty()) {
            return "FilAdh_result";
        }
        return string.replaceAll("[\\\\/:*?\"<>|]", "_").replaceAll("\\s+", "_");
    }
}

