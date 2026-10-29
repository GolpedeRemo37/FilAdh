package org.filadh.fiji.domain;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import org.filadh.fiji.results.MeasurementColumns;

public final class PipelineSettings {
    public static final double FA_MINIMUM_AREA_MICRON2 = 0.09;
    public static final double SF_MINIMUM_LENGTH_MICRON = 1.6;
    public double faThreshold = 0.5;
    public double faMinimumAreaMicron2 = 0.1;
    public int faMinSize = 9;
    public double faMarkerDistanceMicron = 0.432;
    public double sfThreshold = 0.975;
    public double sfMinimumSkeletonLengthMicron = 1.5;
    public int sfMinSkeletonPixels = 14;
    public int classifierMinSize = 0;
    public boolean showIntermediate = true;
    public boolean classifyInAll = true;
    public boolean showResults = true;
    public boolean saveResults = false;
    public boolean openRoiReview = true;
    public boolean useManualPixelSize = false;
    public double manualPixelWidthMicron = 1.0;
    public double manualPixelHeightMicron = 1.0;
    public boolean showFaContextInClassification = true;
    public List<String> selectedMeasurementColumns = new ArrayList<String>(MeasurementColumns.all());
    public File outputDirectory;

    public PipelineSettings copy() {
        PipelineSettings pipelineSettings = new PipelineSettings();
        pipelineSettings.faThreshold = this.faThreshold;
        pipelineSettings.faMinimumAreaMicron2 = this.faMinimumAreaMicron2;
        pipelineSettings.faMinSize = this.faMinSize;
        pipelineSettings.faMarkerDistanceMicron = this.faMarkerDistanceMicron;
        pipelineSettings.sfThreshold = this.sfThreshold;
        pipelineSettings.sfMinimumSkeletonLengthMicron = this.sfMinimumSkeletonLengthMicron;
        pipelineSettings.sfMinSkeletonPixels = this.sfMinSkeletonPixels;
        pipelineSettings.classifierMinSize = this.classifierMinSize;
        pipelineSettings.showIntermediate = this.showIntermediate;
        pipelineSettings.classifyInAll = this.classifyInAll;
        pipelineSettings.showResults = this.showResults;
        pipelineSettings.saveResults = this.saveResults;
        pipelineSettings.openRoiReview = this.openRoiReview;
        pipelineSettings.useManualPixelSize = this.useManualPixelSize;
        pipelineSettings.manualPixelWidthMicron = this.manualPixelWidthMicron;
        pipelineSettings.manualPixelHeightMicron = this.manualPixelHeightMicron;
        pipelineSettings.showFaContextInClassification = this.showFaContextInClassification;
        pipelineSettings.selectedMeasurementColumns = new ArrayList<String>(this.selectedMeasurementColumns);
        pipelineSettings.outputDirectory = this.outputDirectory;
        return pipelineSettings;
    }
}

