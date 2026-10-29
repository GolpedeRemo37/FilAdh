package org.filadh.fiji.processing;

import ij.ImagePlus;
import ij.gui.Roi;
import io.bioimage.modelrunner.tensor.Tensor;
import java.awt.Color;
import org.filadh.fiji.domain.PipelineResults;
import org.filadh.fiji.domain.PipelineSettings;
import org.filadh.fiji.processing.FaWatershed;
import org.filadh.fiji.processing.ImageOps;
import org.filadh.fiji.results.MeasurementTable;
import org.filadh.fiji.results.PhysicalCalibration;
import org.filadh.fiji.results.ScientificMeasurements;
import org.filadh.fiji.runtime.JdllRunner;
import org.filadh.fiji.runtime.PipelineLog;

public final class FocalPipeline {
    private final JdllRunner runner;
    private final PipelineLog log;

    public FocalPipeline(JdllRunner jdllRunner, PipelineLog pipelineLog) {
        this.runner = jdllRunner;
        this.log = pipelineLog;
    }

    public PipelineResults.Focal run(ImagePlus imagePlus, PipelineSettings pipelineSettings) {
        PipelineResults.Focal focal;
        if (imagePlus == null) {
            throw new IllegalArgumentException("Focal-adhesion input is required");
        }
        int n = imagePlus.getWidth();
        int n2 = imagePlus.getHeight();
        int n3 = ImageOps.padSize(n);
        int n4 = ImageOps.padSize(n2);
        PhysicalCalibration physicalCalibration = PhysicalCalibration.require(imagePlus, pipelineSettings);
        double d = pipelineSettings.faMinimumAreaMicron2;
        int n5 = physicalCalibration.areaThresholdPixels(d);
        int n6 = physicalCalibration.markerDistancePixels(pipelineSettings.faMarkerDistanceMicron);
        this.log.write(String.format("FA exact JDLL: %s (%dx%d, padded %dx%d)", imagePlus.getTitle(), n, n2, n3, n4));
        this.log.write(String.format("FA physical calibration: %.9g x %.9g micron/px (%s); %.9g micron^2 -> %d px; watershed %.9g micron -> %d px (rounded)", physicalCalibration.pixelWidthMicron, physicalCalibration.pixelHeightMicron, physicalCalibration.source, d, n5, pipelineSettings.faMarkerDistanceMicron, n6));
        Tensor tensor = null;
        Tensor tensor2 = null;
        Tensor tensor3 = null;
        Tensor tensor4 = null;
        try {
            float[] fArray = ImageOps.normalizedPadded(imagePlus, n3, n4, true);
            tensor = this.runner.buildTensor("fa_enhancement_input", new float[][]{fArray}, n3, n4);
            tensor2 = this.runner.run("fa_enhancement_jdll.pt", "FA enhancement", tensor, 1, n3, n4);
            float[] fArray2 = this.runner.channel(tensor2, 0, n3, n4, n3, n4);
            for (int i = 0; i < fArray2.length; ++i) {
                fArray2[i] = Math.max(0.0f, Math.min(1.0f, fArray2[i]));
            }
            tensor3 = this.runner.buildTensor("fa_segmentation_input", new float[][]{fArray, fArray2}, n3, n4);
            tensor4 = this.runner.run("fa_segmentation_jdll.pt", "FA segmentation", tensor3, 1, n3, n4);
            float[] fArray3 = this.runner.channel(tensor4, 0, n3, n4, n, n2);
            float[] fArray4 = new float[n * n2];
            boolean[] blArray = new boolean[n * n2];
            for (int i = 0; i < fArray4.length; ++i) {
                fArray4[i] = (float)ImageOps.sigmoid(fArray3[i]);
                blArray[i] = (double)fArray4[i] > pipelineSettings.faThreshold;
            }
            int[] nArray = FaWatershed.markerWatershed(blArray, n, n2, n6, n5);
            physicalCalibration.filterAreas(nArray, d);
            boolean[] blArray2 = new boolean[nArray.length];
            for (int i = 0; i < nArray.length; ++i) {
                blArray2[i] = nArray[i] > 0;
            }
            float[] fArray5 = new float[n * n2];
            for (int i = 0; i < n2; ++i) {
                System.arraycopy(fArray2, i * n3, fArray5, i * n, n);
            }
            String string = imagePlus.getTitle();
            ImagePlus imagePlus2 = ImageOps.floatImage(string + "_FA_Enhanced", fArray5, n, n2);
            ImagePlus imagePlus3 = ImageOps.floatImage(string + "_FA_Probability", fArray4, n, n2);
            ImagePlus imagePlus4 = ImageOps.binaryImage(string + "_FA_Binary_Mask", blArray2, n, n2);
            ImagePlus imagePlus5 = ImageOps.labelImage(string + "_FA_Instances", nArray, n, n2);
            ScientificMeasurements.copyCalibration(imagePlus, imagePlus2, imagePlus3, imagePlus4, imagePlus5);
            MeasurementTable measurementTable = ScientificMeasurements.focalAdhesions(nArray, fArray4, imagePlus, pipelineSettings);
            Roi[] roiArray = ImageOps.labelRois(nArray, n, n2, "Focal_Adhesion", Color.YELLOW);
            ImagePlus imagePlus6 = imagePlus.duplicate();
            imagePlus6.setTitle(string + "_FA_ROIs");
            imagePlus6.setOverlay(ImageOps.roiOverlay(roiArray));
            imagePlus6.setProperty("FilAdh.ResultType", (Object)"FA_ROI_REVIEW");
            if (pipelineSettings.showResults) {
                if (pipelineSettings.showIntermediate) {
                    imagePlus2.show();
                    imagePlus3.show();
                    imagePlus4.show();
                }
                imagePlus5.show();
                imagePlus6.show();
                MeasurementTable measurementTable2 = measurementTable.selectColumns(pipelineSettings.selectedMeasurementColumns);
                if (measurementTable2 != null) {
                    measurementTable2.show(string + "_Focal_Adhesion_Measurements");
                }
            }
            this.log.write("Focal adhesions: " + ImageOps.maxLabel(nArray));
            focal = new PipelineResults.Focal(imagePlus5, imagePlus6, imagePlus4, imagePlus3, imagePlus2, measurementTable, roiArray);
        }
        catch (Throwable throwable) {
            JdllRunner.safeClose(tensor4);
            JdllRunner.safeClose(tensor3);
            JdllRunner.safeClose(tensor2);
            JdllRunner.safeClose(tensor);
            throw throwable;
        }
        JdllRunner.safeClose(tensor4);
        JdllRunner.safeClose(tensor3);
        JdllRunner.safeClose(tensor2);
        JdllRunner.safeClose(tensor);
        return focal;
    }
}

