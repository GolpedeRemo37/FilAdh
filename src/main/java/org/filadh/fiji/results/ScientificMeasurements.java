package org.filadh.fiji.results;

import ij.ImagePlus;
import ij.measure.Calibration;
import ij.process.ImageProcessor;
import org.filadh.fiji.domain.PipelineSettings;
import org.filadh.fiji.results.MeasurementTable;
import org.filadh.fiji.results.PhysicalCalibration;

public final class ScientificMeasurements {
    private ScientificMeasurements() {
    }

    public static MeasurementTable focalAdhesions(int[] nArray, float[] fArray, ImagePlus imagePlus, PipelineSettings pipelineSettings) {
        return ScientificMeasurements.measure("FA", nArray, fArray, null, imagePlus, pipelineSettings, false);
    }

    public static MeasurementTable filaments(int[] nArray, float[] fArray, float[] fArray2, ImagePlus imagePlus, PipelineSettings pipelineSettings) {
        return ScientificMeasurements.measure("SF", nArray, fArray, fArray2, imagePlus, pipelineSettings, true);
    }

    private static MeasurementTable measure(String string, int[] nArray, float[] fArray, float[] fArray2, ImagePlus imagePlus, PipelineSettings pipelineSettings, boolean bl) {
        double d;
        if (imagePlus == null || nArray == null || nArray.length != imagePlus.getWidth() * imagePlus.getHeight()) {
            throw new IllegalArgumentException("Labels and raw image must have matching dimensions");
        }
        int n = imagePlus.getWidth();
        int n2 = imagePlus.getHeight();
        int n3 = ScientificMeasurements.maximum(nArray);
        PhysicalCalibration physicalCalibration = PhysicalCalibration.require(imagePlus, pipelineSettings);
        Calibration calibration = ScientificMeasurements.safeCalibration(imagePlus);
        double d2 = physicalCalibration.pixelWidthMicron;
        double d3 = physicalCalibration.pixelHeightMicron;
        String string2 = ScientificMeasurements.cleanUnit(calibration.getUnit());
        String string3 = string2 + "^2";
        int[] nArray2 = new int[n3 + 1];
        double[] dArray = new double[n3 + 1];
        double[] dArray2 = new double[n3 + 1];
        double[] dArray3 = new double[n3 + 1];
        double[] dArray4 = new double[n3 + 1];
        double[] dArray5 = new double[n3 + 1];
        double[] dArray6 = new double[n3 + 1];
        double[] dArray7 = ScientificMeasurements.filled(n3 + 1, Double.POSITIVE_INFINITY);
        double[] dArray8 = ScientificMeasurements.filled(n3 + 1, Double.NEGATIVE_INFINITY);
        double[] dArray9 = new double[n3 + 1];
        double[] dArray10 = new double[n3 + 1];
        double[] dArray11 = new double[n3 + 1];
        ImageProcessor imageProcessor = imagePlus.getProcessor();
        if (imageProcessor == null) {
            throw new IllegalStateException("Raw image has no processor: " + imagePlus.getTitle());
        }
        for (int i = 0; i < n2; ++i) {
            for (int j = 0; j < n; ++j) {
                int n4 = i * n + j;
                int n5 = nArray[n4];
                if (n5 <= 0 || n5 > n3) continue;
                double d4 = ((double)j + 0.5) * d2;
                double d5 = ((double)i + 0.5) * d3;
                double d6 = imageProcessor.getf(j, i);
                int n6 = n5;
                nArray2[n6] = nArray2[n6] + 1;
                int n7 = n5;
                dArray[n7] = dArray[n7] + d4;
                int n8 = n5;
                dArray2[n8] = dArray2[n8] + d5;
                int n9 = n5;
                dArray3[n9] = dArray3[n9] + d4 * d4;
                int n10 = n5;
                dArray4[n10] = dArray4[n10] + d5 * d5;
                int n11 = n5;
                dArray5[n11] = dArray5[n11] + d4 * d5;
                int n12 = n5;
                dArray6[n12] = dArray6[n12] + d6;
                dArray7[n5] = Math.min(dArray7[n5], d6);
                dArray8[n5] = Math.max(dArray8[n5], d6);
                if (fArray != null && n4 < fArray.length) {
                    int n13 = n5;
                    dArray9[n13] = dArray9[n13] + (double)fArray[n4];
                }
                if (fArray2 == null || n4 >= fArray2.length) continue;
                double d7 = fArray2[n4];
                int n14 = n5;
                dArray10[n14] = dArray10[n14] + Math.cos(2.0 * d7);
                int n15 = n5;
                dArray11[n15] = dArray11[n15] + Math.sin(2.0 * d7);
            }
        }
        double[] dArray12 = new double[n3 + 1];
        double[] dArray13 = new double[n3 + 1];
        double[] dArray14 = new double[n3 + 1];
        double[] dArray15 = new double[n3 + 1];
        for (int i = 1; i <= n3; ++i) {
            if (nArray2[i] == 0) continue;
            double d8 = nArray2[i];
            dArray12[i] = dArray[i] / d8;
            dArray13[i] = dArray2[i] / d8;
            double d9 = Math.max(0.0, dArray3[i] / d8 - dArray12[i] * dArray12[i]);
            d = Math.max(0.0, dArray4[i] / d8 - dArray13[i] * dArray13[i]);
            double d10 = dArray5[i] / d8 - dArray12[i] * dArray13[i];
            double d11 = 0.5 * Math.atan2(2.0 * d10, d9 - d);
            dArray14[i] = ScientificMeasurements.undirectedAngle(d11);
            double d12 = d9 + d;
            double d13 = Math.sqrt(Math.max(0.0, (d9 - d) * (d9 - d) + 4.0 * d10 * d10));
            double d14 = Math.max(0.0, (d12 + d13) / 2.0);
            dArray15[i] = 4.0 * Math.sqrt(d14);
        }
        double[] dArray16 = ScientificMeasurements.filled(n3 + 1, Double.POSITIVE_INFINITY);
        double[] dArray17 = ScientificMeasurements.filled(n3 + 1, Double.NEGATIVE_INFINITY);
        if (bl) {
            for (int i = 0; i < n2; ++i) {
                for (int j = 0; j < n; ++j) {
                    int n16 = nArray[i * n + j];
                    if (n16 <= 0 || n16 > n3) continue;
                    d = ((double)j + 0.5) * d2 * Math.cos(dArray14[n16]) + ((double)i + 0.5) * d3 * Math.sin(dArray14[n16]);
                    dArray16[n16] = Math.min(dArray16[n16], d);
                    dArray17[n16] = Math.max(dArray17[n16], d);
                }
            }
        }
        MeasurementTable measurementTable = new MeasurementTable("Object_Type", "Object_ID", "Area_px", "Area_calibrated", "Area_unit", "Centroid_X_px", "Centroid_Y_px", "Centroid_X_calibrated", "Centroid_Y_calibrated", "Length_px", "Length_calibrated", "Length_unit", "Orientation_deg", "Mean_raw_intensity", "Min_raw_intensity", "Max_raw_intensity", "Integrated_raw_intensity", "Mean_model_probability", "Length_method", "FA_probability_threshold", "FA_minimum_area_micron2", "FA_minimum_area_resolved_px", "FA_marker_distance_px", "SF_probability_threshold", "SF_minimum_skeleton_length_micron", "SF_minimum_skeleton_length_resolved_px");
        for (int i = 1; i <= n3; ++i) {
            double d15;
            double d16;
            if (nArray2[i] == 0) continue;
            double d17 = nArray2[i];
            if (bl) {
                d16 = Math.abs(d2 * Math.cos(dArray14[i])) + Math.abs(d3 * Math.sin(dArray14[i]));
                d15 = dArray17[i] - dArray16[i] + d16;
            } else {
                d15 = dArray15[i];
            }
            d16 = Math.sqrt(d2 * d3);
            double d18 = d15 / ScientificMeasurements.positive(d16, 1.0);
            measurementTable.addRow(string, i, nArray2[i], (double)nArray2[i] * d2 * d3, string3, dArray12[i] / d2 - 0.5, dArray13[i] / d3 - 0.5, dArray12[i], dArray13[i], d18, d15, string2, Math.toDegrees(dArray14[i]), dArray6[i] / d17, dArray7[i], dArray8[i], dArray6[i], fArray == null ? Double.NaN : dArray9[i] / d17, bl ? "calibrated major-axis projected extent" : "second-moment major axis", pipelineSettings.faThreshold, pipelineSettings.faMinimumAreaMicron2, physicalCalibration.areaThresholdPixels(pipelineSettings.faMinimumAreaMicron2), physicalCalibration.markerDistancePixels(pipelineSettings.faMarkerDistanceMicron), pipelineSettings.sfThreshold, pipelineSettings.sfMinimumSkeletonLengthMicron, physicalCalibration.lengthThresholdPixels(pipelineSettings.sfMinimumSkeletonLengthMicron));
        }
        return measurementTable;
    }

    public static void copyCalibration(ImagePlus imagePlus, ImagePlus ... imagePlusArray) {
        if (imagePlus == null || imagePlusArray == null) {
            return;
        }
        Calibration calibration = imagePlus.getCalibration();
        if (calibration == null) {
            return;
        }
        for (ImagePlus imagePlus2 : imagePlusArray) {
            if (imagePlus2 == null) continue;
            imagePlus2.setCalibration(calibration.copy());
        }
    }

    public static Calibration safeCalibration(ImagePlus imagePlus) {
        Calibration calibration = imagePlus == null ? null : imagePlus.getCalibration();
        return calibration == null ? new Calibration() : calibration;
    }

    private static int maximum(int[] nArray) {
        int n = 0;
        for (int n2 : nArray) {
            n = Math.max(n, n2);
        }
        return n;
    }

    private static double[] filled(int n, double d) {
        double[] dArray = new double[n];
        for (int i = 0; i < n; ++i) {
            dArray[i] = d;
        }
        return dArray;
    }

    private static double undirectedAngle(double d) {
        while (d < 0.0) {
            d += Math.PI;
        }
        while (d >= Math.PI) {
            d -= Math.PI;
        }
        return d;
    }

    private static double positive(double d, double d2) {
        return Double.isFinite(d) && d > 0.0 ? d : d2;
    }

    private static String cleanUnit(String string) {
        if (string == null || string.trim().isEmpty()) {
            return "pixel";
        }
        String string2 = string.trim();
        if ("pixels".equalsIgnoreCase(string2) || "px".equalsIgnoreCase(string2)) {
            return "pixel";
        }
        return string2;
    }
}

