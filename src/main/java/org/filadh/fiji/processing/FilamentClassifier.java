package org.filadh.fiji.processing;

import ij.ImagePlus;
import ij.gui.Overlay;
import ij.gui.Roi;
import ij.measure.Calibration;
import ij.process.ByteProcessor;
import ij.process.ImageProcessor;
import io.bioimage.modelrunner.tensor.Tensor;
import java.awt.Color;
import java.util.ArrayList;
import javax.swing.SwingUtilities;
import org.filadh.fiji.domain.PipelineResults;
import org.filadh.fiji.domain.PipelineSettings;
import org.filadh.fiji.processing.ClassifierNormalization;
import org.filadh.fiji.processing.ImageOps;
import org.filadh.fiji.results.MeasurementTable;
import org.filadh.fiji.results.PhysicalCalibration;
import org.filadh.fiji.results.ScientificMeasurements;
import org.filadh.fiji.runtime.JdllRunner;
import org.filadh.fiji.runtime.PipelineLog;
import org.filadh.fiji.ui.ClassificationLegend;

public final class FilamentClassifier {
    public static final String[] CLASSES = new String[]{"Background", "Dorsal", "Ventral", "Peripheral"};
    private final JdllRunner runner;
    private final PipelineLog log;

    public FilamentClassifier(JdllRunner jdllRunner, PipelineLog pipelineLog) {
        if (jdllRunner == null) {
            throw new IllegalArgumentException("JDLL runner is required");
        }
        if (pipelineLog == null) {
            throw new IllegalArgumentException("Pipeline log is required");
        }
        this.runner = jdllRunner;
        this.log = pipelineLog;
    }

    public PipelineResults.Classification run(ImagePlus imagePlus, ImagePlus imagePlus2, final ImagePlus imagePlus3, final PipelineSettings pipelineSettings) {
        PipelineResults.Classification classification;
        FilamentClassifier.validateInputs(imagePlus, imagePlus2, imagePlus3, pipelineSettings);
        int n = imagePlus3.getWidth();
        int n2 = imagePlus3.getHeight();
        int[] nArray = FilamentClassifier.copyLabelPixels(imagePlus, n, n2);
        int n3 = FilamentClassifier.maximumLabel(nArray);
        if (n3 == 0) {
            this.log.write("Filament classification skipped: the filament label image contains no objects.");
            return this.createEmptyResult(imagePlus3, n, n2, pipelineSettings.showResults);
        }
        int n4 = ImageOps.padSize(n);
        int n5 = ImageOps.padSize(n2);
        Tensor tensor = null;
        Tensor tensor2 = null;
        try {
            int n6;
            double d;
            double d2;
            double d3;
            float[] fArray = FilamentClassifier.binaryPaddedFromLabels(nArray, n, n2, n4, n5);
            float[] fArray2 = ImageOps.binaryPadded(imagePlus2, n4, n5);
            float[] fArray3 = ClassifierNormalization.percentilePadded(imagePlus3, n4, n5, false);
            tensor = this.runner.buildTensor("classifier_input", new float[][]{fArray, fArray2, fArray3}, n4, n5);
            tensor2 = this.runner.run("filament_classifier_jdll.pt", "Filament classifier", tensor, 4, n4, n5);
            float[][] fArrayArray = new float[4][];
            for (int i = 0; i < fArrayArray.length; ++i) {
                fArrayArray[i] = this.runner.channel(tensor2, i, n4, n5, n, n2);
            }
            double[][] dArray = new double[n3 + 1][4];
            int[] nArray2 = new int[n3 + 1];
            for (int i = 0; i < nArray.length; ++i) {
                int n7 = nArray[i];
                if (n7 <= 0 || n7 > n3) continue;
                float f = fArrayArray[0][i];
                float f2 = fArrayArray[1][i];
                float f3 = fArrayArray[2][i];
                float f4 = fArrayArray[3][i];
                float f5 = Math.max(Math.max(f, f2), Math.max(f3, f4));
                double d4 = Math.exp(f - f5);
                double d5 = Math.exp(f2 - f5);
                d3 = Math.exp(f3 - f5);
                d2 = Math.exp(f4 - f5);
                d = d4 + d5 + d3 + d2 + 1.0E-12;
                double[] dArray2 = dArray[n7];
                dArray2[1] = dArray2[1] + d5 / d;
                double[] dArray3 = dArray[n7];
                dArray3[2] = dArray3[2] + d3 / d;
                double[] dArray4 = dArray[n7];
                dArray4[3] = dArray4[3] + d2 / d;
                int n8 = n7;
                nArray2[n8] = nArray2[n8] + 1;
            }
            int[] nArray3 = new int[n3 + 1];
            PhysicalCalibration physicalCalibration = PhysicalCalibration.require(imagePlus3, pipelineSettings);
            Calibration calibration = ScientificMeasurements.safeCalibration(imagePlus3);
            double d6 = physicalCalibration.pixelWidthMicron;
            double d7 = physicalCalibration.pixelHeightMicron;
            String string = calibration.getUnit() == null || calibration.getUnit().trim().isEmpty() ? "pixel" : calibration.getUnit().trim();
            final MeasurementTable measurementTable = FilamentClassifier.classificationTable();
            for (int i = 1; i <= n3; ++i) {
                if (nArray2[i] <= 0) continue;
                n6 = 1;
                if (dArray[i][2] > dArray[i][n6]) {
                    n6 = 2;
                }
                if (dArray[i][3] > dArray[i][n6]) {
                    n6 = 3;
                }
                nArray3[i] = n6;
                d3 = dArray[i][1] / (double)nArray2[i];
                d2 = dArray[i][2] / (double)nArray2[i];
                d = dArray[i][3] / (double)nArray2[i];
                double d8 = n6 == 1 ? d3 : (n6 == 2 ? d2 : d);
                measurementTable.addRow(i, n6, CLASSES[n6], FilamentClassifier.classColor(n6), d3, d2, d, d8, nArray2[i], (double)nArray2[i] * d6 * d7, string + "^2", pipelineSettings.faThreshold, pipelineSettings.faMinimumAreaMicron2, physicalCalibration.areaThresholdPixels(pipelineSettings.faMinimumAreaMicron2), physicalCalibration.markerDistancePixels(pipelineSettings.faMarkerDistanceMicron), pipelineSettings.sfThreshold, pipelineSettings.sfMinimumSkeletonLengthMicron, physicalCalibration.lengthThresholdPixels(pipelineSettings.sfMinimumSkeletonLengthMicron));
            }
            byte[] byArray = new byte[n * n2];
            for (n6 = 0; n6 < byArray.length; ++n6) {
                int n9 = nArray[n6];
                int n10 = n9 > 0 && n9 <= n3 ? nArray3[n9] : 0;
                byArray[n6] = (byte)n10;
            }
            final ImagePlus imagePlus4 = new ImagePlus(imagePlus3.getTitle() + "_SF_Classes", (ImageProcessor)new ByteProcessor(n, n2, byArray, null));
            imagePlus4.setLut(ImageOps.classifierLut());
            ScientificMeasurements.copyCalibration(imagePlus3, imagePlus4);
            FilamentClassifier.attachLegend(imagePlus4);
            Roi[] roiArray = FilamentClassifier.classificationRois(nArray, n, n2, nArray3);
            imagePlus4.setProperty("FilAdh.ResultType", (Object)"SF_CLASSIFICATION_REVIEW");
            imagePlus4.setProperty("FilAdh.ReviewROIs", (Object)roiArray);
            if (pipelineSettings.showResults) {
                SwingUtilities.invokeLater(new Runnable(){

                    @Override
                    public void run() {
                        imagePlus4.show();
                        MeasurementTable measurementTable2 = measurementTable.selectColumns(pipelineSettings.selectedMeasurementColumns);
                        if (measurementTable2 != null) {
                            measurementTable2.show(imagePlus3.getTitle() + "_Actin_Filament_Classification");
                        }
                        ClassificationLegend.showLegend();
                    }
                });
            }
            this.log.write("Object-level probability voting complete. Objects considered: " + n3);
            classification = new PipelineResults.Classification(imagePlus4, measurementTable, roiArray, nArray, nArray3);
        }
        catch (Throwable throwable) {
            JdllRunner.safeClose(tensor2);
            JdllRunner.safeClose(tensor);
            throw throwable;
        }
        JdllRunner.safeClose(tensor2);
        JdllRunner.safeClose(tensor);
        return classification;
    }

    private static void validateInputs(ImagePlus imagePlus, ImagePlus imagePlus2, ImagePlus imagePlus3, PipelineSettings pipelineSettings) {
        if (imagePlus == null || imagePlus2 == null || imagePlus3 == null) {
            throw new IllegalArgumentException("Classifier requires SF labels, FA mask and raw filament image");
        }
        if (pipelineSettings == null) {
            throw new IllegalArgumentException("Classifier settings are required");
        }
        int n = imagePlus3.getWidth();
        int n2 = imagePlus3.getHeight();
        if (n <= 0 || n2 <= 0) {
            throw new IllegalArgumentException("Raw filament image has invalid dimensions");
        }
        if (imagePlus.getWidth() != n || imagePlus.getHeight() != n2 || imagePlus2.getWidth() != n || imagePlus2.getHeight() != n2) {
            throw new IllegalArgumentException("Classifier inputs must have identical dimensions");
        }
    }

    private static int[] copyLabelPixels(ImagePlus imagePlus, int n, int n2) {
        ImageProcessor imageProcessor = imagePlus.getProcessor();
        if (imageProcessor == null && imagePlus.getStack() != null && imagePlus.getStackSize() > 0) {
            int n3 = Math.max(1, Math.min(imagePlus.getCurrentSlice(), imagePlus.getStackSize()));
            imageProcessor = imagePlus.getStack().getProcessor(n3);
        }
        if (imageProcessor == null) {
            throw new IllegalStateException("The filament label image has no processor: " + imagePlus.getTitle());
        }
        int[] nArray = new int[n * n2];
        for (int i = 0; i < n2; ++i) {
            int n4 = i * n;
            for (int j = 0; j < n; ++j) {
                int n5 = (int)imageProcessor.getf(j, i);
                nArray[n4 + j] = Math.max(0, n5);
            }
        }
        return nArray;
    }

    private static float[] binaryPaddedFromLabels(int[] nArray, int n, int n2, int n3, int n4) {
        if (nArray == null || nArray.length != n * n2) {
            throw new IllegalArgumentException("Filament labels do not match image dimensions");
        }
        float[] fArray = new float[n3 * n4];
        for (int i = 0; i < n4; ++i) {
            int n5 = Math.min(n2 - 1, i);
            int n6 = n5 * n;
            int n7 = i * n3;
            for (int j = 0; j < n3; ++j) {
                int n8 = Math.min(n - 1, j);
                fArray[n7 + j] = nArray[n6 + n8] > 0 ? 1.0f : 0.0f;
            }
        }
        return fArray;
    }

    private static int maximumLabel(int[] nArray) {
        int n = 0;
        for (int n2 : nArray) {
            if (n2 <= n) continue;
            n = n2;
        }
        return n;
    }

    private PipelineResults.Classification createEmptyResult(final ImagePlus imagePlus, int n, int n2, boolean bl) {
        byte[] byArray = new byte[n * n2];
        final ImagePlus imagePlus2 = new ImagePlus(imagePlus.getTitle() + "_SF_Classes", (ImageProcessor)new ByteProcessor(n, n2, byArray, null));
        imagePlus2.setLut(ImageOps.classifierLut());
        ScientificMeasurements.copyCalibration(imagePlus, imagePlus2);
        FilamentClassifier.attachLegend(imagePlus2);
        final MeasurementTable measurementTable = FilamentClassifier.classificationTable();
        if (bl) {
            SwingUtilities.invokeLater(new Runnable(){

                @Override
                public void run() {
                    imagePlus2.show();
                    measurementTable.show(imagePlus.getTitle() + "_SF_Classification");
                    ClassificationLegend.showLegend();
                }
            });
        }
        return new PipelineResults.Classification(imagePlus2, measurementTable, new Roi[0], new int[n * n2], new int[1]);
    }

    private static Roi[] classificationRois(int[] nArray, int n, int n2, int[] nArray2) {
        Roi[] roiArray = ImageOps.labelRois(nArray, n, n2, "Actin_Filament", Color.WHITE);
        ArrayList<Roi> arrayList = new ArrayList<Roi>();
        for (Roi roi : roiArray) {
            int n3 = FilamentClassifier.parseInt(roi.getProperty("FilAdh.ObjectID"));
            int n4 = n3 > 0 && n3 < nArray2.length ? nArray2[n3] : 0;
            int n5 = n4;
            if (n4 <= 0) continue;
            roi.setProperty("FilAdh.ClassID", String.valueOf(n4));
            roi.setName(String.format("Actin_Filament_%05d__%s", n3, CLASSES[n4]));
            roi.setStrokeColor(FilamentClassifier.classColorValue(n4));
            arrayList.add(roi);
        }
        return arrayList.toArray(new Roi[arrayList.size()]);
    }

    public static void addFocalContext(PipelineResults.Classification classification, Roi[] roiArray) {
        if (classification == null || classification.image == null || roiArray == null) {
            return;
        }
        Overlay overlay = new Overlay();
        Color color = new Color(0, 255, 0, 128);
        for (Roi roi : roiArray) {
            if (roi == null) continue;
            Roi roi2 = (Roi)roi.clone();
            roi2.setName("FA_context__" + roi.getName());
            roi2.setStrokeColor(color);
            roi2.setFillColor(color);
            roi2.setStrokeWidth(1.0);
            roi2.setProperty("FilAdh.ContextOnly", "true");
            overlay.add(roi2);
        }
        classification.image.setOverlay(overlay);
        classification.image.setProperty("FilAdh.FAContext", (Object)"50% transparent green");
    }

    private static int parseInt(String string) {
        try {
            return Integer.parseInt(string);
        }
        catch (RuntimeException runtimeException) {
            return -1;
        }
    }

    public static Color classColorValue(int n) {
        switch (n) {
            case 1: {
                return new Color(0, 190, 190);
            }
            case 2: {
                return Color.MAGENTA;
            }
            case 3: {
                return Color.YELLOW;
            }
        }
        return Color.BLACK;
    }

    private static MeasurementTable classificationTable() {
        return new MeasurementTable("Filament_ID", "Class_ID", "Class_Label", "Class_Color", "Probability_Dorsal", "Probability_Ventral", "Probability_Peripheral", "Winning_class_confidence", "Area_px", "Area_calibrated", "Area_unit", "FA_probability_threshold", "FA_minimum_area_micron2", "FA_minimum_area_resolved_px", "FA_marker_distance_px", "SF_probability_threshold", "SF_minimum_skeleton_length_micron", "SF_minimum_skeleton_length_resolved_px");
    }

    public static String classLegend() {
        return "0=Background; 1=Dorsal; 2=Ventral; 3=Peripheral";
    }

    public static String classColor(int n) {
        switch (n) {
            case 1: {
                return "cyan";
            }
            case 2: {
                return "magenta";
            }
            case 3: {
                return "yellow";
            }
        }
        return "black";
    }

    public static void showClassificationLegend() {
        ClassificationLegend.showLegend();
    }

    private static void attachLegend(ImagePlus imagePlus) {
        if (imagePlus == null) {
            return;
        }
        String string = "FilAdh biological class legend\n0,Background\n1,Dorsal\n2,Ventral\n3,Peripheral\nClass assignment does not dilate or erode pixels; it reuses the SF label mask.\n";
        imagePlus.setProperty("FilAdh_Class_Legend", (Object)FilamentClassifier.classLegend());
        imagePlus.setProperty("FilAdh_Class_Morphology", (Object)"No dilation is applied during classification; class pixels exactly follow the Actin Filament label image.");
        imagePlus.setProperty("Info", (Object)string);
    }

    private static double validPixelSize(double d) {
        return Double.isFinite(d) && d > 0.0 ? d : 1.0;
    }
}

