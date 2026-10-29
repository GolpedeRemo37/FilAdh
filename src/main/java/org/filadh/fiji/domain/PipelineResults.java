package org.filadh.fiji.domain;

import ij.ImagePlus;
import ij.gui.Roi;
import org.filadh.fiji.results.MeasurementTable;

public final class PipelineResults {
    private PipelineResults() {
    }

    public static final class Focal {
        public final ImagePlus labeledImage;
        public final ImagePlus roiImage;
        public final ImagePlus binaryMask;
        public final ImagePlus probability;
        public final ImagePlus enhanced;
        public final MeasurementTable measurements;
        public final Roi[] rois;

        public Focal(ImagePlus imagePlus, ImagePlus imagePlus2, ImagePlus imagePlus3, ImagePlus imagePlus4, MeasurementTable measurementTable) {
            this(imagePlus, null, imagePlus2, imagePlus3, imagePlus4, measurementTable, new Roi[0]);
        }

        public Focal(ImagePlus imagePlus, ImagePlus imagePlus2, ImagePlus imagePlus3, ImagePlus imagePlus4, MeasurementTable measurementTable, Roi[] roiArray) {
            this(imagePlus, null, imagePlus2, imagePlus3, imagePlus4, measurementTable, roiArray);
        }

        public Focal(ImagePlus imagePlus, ImagePlus imagePlus2, ImagePlus imagePlus3, ImagePlus imagePlus4, ImagePlus imagePlus5, MeasurementTable measurementTable, Roi[] roiArray) {
            this.labeledImage = imagePlus;
            this.roiImage = imagePlus2;
            this.binaryMask = imagePlus3;
            this.probability = imagePlus4;
            this.enhanced = imagePlus5;
            this.measurements = measurementTable;
            this.rois = roiArray == null ? new Roi[]{} : roiArray;
        }
    }

    public static final class Filaments {
        public final ImagePlus labeledImage;
        public final ImagePlus roiImage;
        public final ImagePlus binaryMask;
        public final ImagePlus probability;
        public final ImagePlus orientation;
        public final MeasurementTable measurements;
        public final Roi[] rois;

        public Filaments(ImagePlus imagePlus, ImagePlus imagePlus2, ImagePlus imagePlus3, ImagePlus imagePlus4, MeasurementTable measurementTable) {
            this(imagePlus, null, imagePlus2, imagePlus3, imagePlus4, measurementTable, new Roi[0]);
        }

        public Filaments(ImagePlus imagePlus, ImagePlus imagePlus2, ImagePlus imagePlus3, ImagePlus imagePlus4, MeasurementTable measurementTable, Roi[] roiArray) {
            this(imagePlus, null, imagePlus2, imagePlus3, imagePlus4, measurementTable, roiArray);
        }

        public Filaments(ImagePlus imagePlus, ImagePlus imagePlus2, ImagePlus imagePlus3, ImagePlus imagePlus4, ImagePlus imagePlus5, MeasurementTable measurementTable, Roi[] roiArray) {
            this.labeledImage = imagePlus;
            this.roiImage = imagePlus2;
            this.binaryMask = imagePlus3;
            this.probability = imagePlus4;
            this.orientation = imagePlus5;
            this.measurements = measurementTable;
            this.rois = roiArray == null ? new Roi[]{} : roiArray;
        }
    }

    public static final class Classification {
        public final ImagePlus image;
        public final MeasurementTable measurements;
        public final Roi[] rois;
        public final int[] objectLabels;
        public final int[] assignedClasses;

        public Classification(ImagePlus imagePlus, MeasurementTable measurementTable) {
            this(imagePlus, measurementTable, new Roi[0], new int[0], new int[0]);
        }

        public Classification(ImagePlus imagePlus, MeasurementTable measurementTable, Roi[] roiArray, int[] nArray, int[] nArray2) {
            this.image = imagePlus;
            this.measurements = measurementTable;
            this.rois = roiArray == null ? new Roi[]{} : roiArray;
            this.objectLabels = nArray == null ? new int[]{} : nArray;
            this.assignedClasses = nArray2 == null ? new int[]{} : nArray2;
        }
    }
}

