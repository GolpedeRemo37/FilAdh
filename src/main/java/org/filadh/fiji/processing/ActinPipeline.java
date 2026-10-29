package org.filadh.fiji.processing;

import ij.ImagePlus;
import ij.gui.Roi;
import io.bioimage.modelrunner.tensor.Tensor;
import java.awt.Color;
import org.filadh.fiji.domain.PipelineResults;
import org.filadh.fiji.domain.PipelineSettings;
import org.filadh.fiji.processing.ImageOps;
import org.filadh.fiji.processing.SfInclusion;
import org.filadh.fiji.results.MeasurementTable;
import org.filadh.fiji.results.PhysicalCalibration;
import org.filadh.fiji.results.ScientificMeasurements;
import org.filadh.fiji.runtime.JdllRunner;
import org.filadh.fiji.runtime.PipelineLog;
import org.filadh.postprocess.ActinAngleGraphSectionDilateV3;

public final class ActinPipeline {
    private final JdllRunner runner;
    private final PipelineLog log;

    public ActinPipeline(JdllRunner jdllRunner, PipelineLog pipelineLog) {
        this.runner = jdllRunner;
        this.log = pipelineLog;
    }

    private static ActinAngleGraphSectionDilateV3.Config config(int n) {
        ActinAngleGraphSectionDilateV3.Config config = new ActinAngleGraphSectionDilateV3.Config();
        config.maxBranchLengthPx = 10;
        config.minSkeletonPixels = n;
        config.finalMinSkeletonPixels = n;
        config.minSize = 8;
        config.pathAngleJumpDeg = 40.0;
        config.angleWindowPx = 6;
        config.minCutSpacingPx = 10;
        config.cutRadiusPx = 1;
        config.suppressPathCutsNearJunctionPx = 2;
        config.junctionMinArms = 2;
        config.junctionArmLengthPx = 10;
        config.junctionCutRadiusPx = 1;
        config.junctionReconnectOppositeArms = true;
        config.junctionSameAngleDeg = 20.0;
        config.junctionOppositeDirDeg = 30.0;
        config.junctionMaxBridgePx = 45.0;
        config.junctionBridgeRadiusPx = 0;
        config.keepCutGaps = false;
        config.cutGapRadiusPx = -1;
        config.finalJunctionCleanup = true;
        config.finalJunctionCutRadiusPx = 1;
        config.finalConnectivity = 2;
        config.tangentSampleRadiusPx = 1;
        config.minValidTangentPx = 2;
        config.initialDilationIterations = 1;
        config.maxAdaptiveDilationIterations = 10;
        config.connectivity = 2;
        return config;
    }

    public PipelineResults.Filaments run(ImagePlus imagePlus, PipelineSettings pipelineSettings) {
        PipelineResults.Filaments filaments;
        if (imagePlus == null) {
            throw new IllegalArgumentException("Filament input is required");
        }
        int n = imagePlus.getWidth();
        int n2 = imagePlus.getHeight();
        int n3 = ImageOps.padSize(n);
        int n4 = ImageOps.padSize(n2);
        PhysicalCalibration physicalCalibration = PhysicalCalibration.require(imagePlus, pipelineSettings);
        double d = pipelineSettings.sfMinimumSkeletonLengthMicron;
        int n5 = physicalCalibration.lengthThresholdPixels(d);
        this.log.write(String.format("SF exact JDLL: %s (%dx%d, padded %dx%d)", imagePlus.getTitle(), n, n2, n3, n4));
        this.log.write(String.format("SF physical calibration: %.9g x %.9g micron/px (%s); %.9g micron -> %d skeleton px", physicalCalibration.pixelWidthMicron, physicalCalibration.pixelHeightMicron, physicalCalibration.source, d, n5));
        Tensor tensor = null;
        Tensor tensor2 = null;
        try {
            float[] fArray = ImageOps.normalizedPadded(imagePlus, n3, n4, true);
            tensor = this.runner.buildTensor("sf_input", new float[][]{fArray}, n3, n4);
            tensor2 = this.runner.run("sf_mask_tangent_jdll.pt", "SF mask and tangent", tensor, 3, n3, n4);
            float[] fArray2 = this.runner.channel(tensor2, 0, n3, n4, n, n2);
            float[] fArray3 = this.runner.channel(tensor2, 1, n3, n4, n, n2);
            float[] fArray4 = this.runner.channel(tensor2, 2, n3, n4, n, n2);
            float[] fArray5 = new float[n * n2];
            boolean[] blArray = new boolean[n * n2];
            float[] fArray6 = new float[n * n2];
            boolean[] blArray2 = new boolean[n * n2];
            for (int i = 0; i < fArray5.length; ++i) {
                double d2;
                fArray5[i] = (float)ImageOps.sigmoid(fArray2[i]);
                blArray[i] = (double)fArray5[i] > pipelineSettings.sfThreshold;
                for (d2 = 0.5 * Math.atan2(fArray4[i], fArray3[i]); d2 < 0.0; d2 += Math.PI) {
                }
                while (d2 >= Math.PI) {
                    d2 -= Math.PI;
                }
                fArray6[i] = (float)d2;
                blArray2[i] = blArray[i] && (double)(Math.abs(fArray3[i]) + Math.abs(fArray4[i])) > 1.0E-6;
            }
            this.log.write("Starting compiled tangent-guided V3 postprocessing...");
            ActinAngleGraphSectionDilateV3.Result result = ActinAngleGraphSectionDilateV3.process(blArray, fArray6, blArray2, n, n2, ActinPipeline.config(n5));
            int[] nArray = result.labels;
            SfInclusion.filterFilamentLengths(physicalCalibration, nArray, fArray6, n, n2, d);
            boolean[] blArray3 = new boolean[nArray.length];
            for (int i = 0; i < nArray.length; ++i) {
                blArray3[i] = nArray[i] > 0;
            }
            String string = imagePlus.getTitle();
            ImagePlus imagePlus2 = ImageOps.floatImage(string + "_SF_Probability", fArray5, n, n2);
            ImagePlus imagePlus3 = ImageOps.binaryImage(string + "_SF_Semantic_Mask", blArray, n, n2);
            ImagePlus imagePlus4 = ImageOps.binaryImage(string + "_SF_Reconstructed_Mask", blArray3, n, n2);
            ImagePlus imagePlus5 = ImageOps.labelImage(string + "_SF_Instances", nArray, n, n2);
            ImagePlus imagePlus6 = ImageOps.orientationImage(string + "_SF_Tangent", fArray6, blArray2, blArray, n, n2);
            ScientificMeasurements.copyCalibration(imagePlus, imagePlus2, imagePlus3, imagePlus4, imagePlus5, imagePlus6);
            MeasurementTable measurementTable = ScientificMeasurements.filaments(nArray, fArray5, fArray6, imagePlus, pipelineSettings);
            Roi[] roiArray = ImageOps.labelRois(nArray, n, n2, "Actin_Filament", Color.GREEN);
            ImagePlus imagePlus7 = imagePlus.duplicate();
            imagePlus7.setTitle(string + "_SF_ROIs");
            imagePlus7.setOverlay(ImageOps.roiOverlay(roiArray));
            imagePlus7.setProperty("FilAdh.ResultType", (Object)"SF_ROI_REVIEW");
            if (pipelineSettings.showResults) {
                if (pipelineSettings.showIntermediate) {
                    imagePlus2.show();
                    imagePlus3.show();
                    imagePlus6.show();
                    imagePlus4.show();
                }
                imagePlus5.show();
                imagePlus7.show();
                MeasurementTable measurementTable2 = measurementTable.selectColumns(pipelineSettings.selectedMeasurementColumns);
                if (measurementTable2 != null) {
                    measurementTable2.show(string + "_Actin_Filament_Measurements");
                }
            }
            this.log.write("Filaments: " + ImageOps.maxLabel(nArray));
            if (result.stats != null) {
                this.log.write("V3 stats: " + result.stats);
            }
            filaments = new PipelineResults.Filaments(imagePlus5, imagePlus7, imagePlus4, imagePlus2, imagePlus6, measurementTable, roiArray);
        }
        catch (Throwable throwable) {
            JdllRunner.safeClose(tensor2);
            JdllRunner.safeClose(tensor);
            throw throwable;
        }
        JdllRunner.safeClose(tensor2);
        JdllRunner.safeClose(tensor);
        return filaments;
    }
}

