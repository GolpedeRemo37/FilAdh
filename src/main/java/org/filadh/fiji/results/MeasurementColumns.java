package org.filadh.fiji.results;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class MeasurementColumns {
    private static final LinkedHashMap<String, String> DEFINITIONS = new LinkedHashMap();
    private static final Set<String> CLASSIFICATION_ONLY = new HashSet<String>(Arrays.asList("Filament_ID", "Class_ID", "Class_Label", "Class_Color", "Probability_Dorsal", "Probability_Ventral", "Probability_Peripheral", "Winning_class_confidence"));
    private static final Set<String> SEGMENTATION_ONLY = new HashSet<String>(Arrays.asList("Object_Type", "Object_ID", "Centroid_X_px", "Centroid_Y_px", "Centroid_X_calibrated", "Centroid_Y_calibrated", "Length_px", "Length_calibrated", "Length_unit", "Orientation_deg", "Mean_raw_intensity", "Min_raw_intensity", "Max_raw_intensity", "Integrated_raw_intensity", "Mean_model_probability", "Length_method"));

    private MeasurementColumns() {
    }

    private static void add(String string, String string2) {
        DEFINITIONS.put(string, string2);
    }

    public static List<String> all() {
        return Collections.unmodifiableList(new ArrayList<String>(DEFINITIONS.keySet()));
    }

    public static Map<String, String> definitions() {
        return Collections.unmodifiableMap(DEFINITIONS);
    }

    public static boolean appearsInFocalAdhesions(String string) {
        return DEFINITIONS.containsKey(string) && !CLASSIFICATION_ONLY.contains(string);
    }

    public static boolean appearsInActinFilaments(String string) {
        return DEFINITIONS.containsKey(string) && !CLASSIFICATION_ONLY.contains(string);
    }

    public static boolean appearsInClassification(String string) {
        return DEFINITIONS.containsKey(string) && !SEGMENTATION_ONLY.contains(string);
    }

    static {
        MeasurementColumns.add("Object_Type", "Object family: focal adhesion (FA) or actin filament (SF); e.g. FA.");
        MeasurementColumns.add("Object_ID", "Stable object number paired with its ROI; e.g. object 17 matches ROI 17.");
        MeasurementColumns.add("Filament_ID", "Stable actin-filament number paired with its ROI; e.g. filament 8 matches ROI 8.");
        MeasurementColumns.add("Class_ID", "Editable class number: 1 dorsal, 2 ventral, 3 peripheral.");
        MeasurementColumns.add("Class_Label", "Editable biological class name.");
        MeasurementColumns.add("Class_Color", "Display color assigned to the biological class.");
        MeasurementColumns.add("Probability_Dorsal", "Mean dorsal probability over the filament; e.g. 0.82 means 82% dorsal support.");
        MeasurementColumns.add("Probability_Ventral", "Mean ventral probability over the filament; e.g. 0.12 means 12% ventral support.");
        MeasurementColumns.add("Probability_Peripheral", "Mean peripheral probability over the filament; e.g. 0.06 means 6% peripheral support.");
        MeasurementColumns.add("Winning_class_confidence", "Probability of the selected class; e.g. Dorsal with 0.82 confidence.");
        MeasurementColumns.add("Area_px", "Number of pixels in the structure; e.g. 10 pixels.");
        MeasurementColumns.add("Area_calibrated", "Physical area after XY calibration; e.g. 10 pixels at 1 x 1 micron/px = 10 micron^2.");
        MeasurementColumns.add("Area_unit", "Unit for Area_calibrated; e.g. micron^2.");
        MeasurementColumns.add("Centroid_X_px", "Object centroid X coordinate in pixels.");
        MeasurementColumns.add("Centroid_Y_px", "Object centroid Y coordinate in pixels.");
        MeasurementColumns.add("Centroid_X_calibrated", "Centroid X in physical units; e.g. X=10 px at 0.2 micron/px gives about 2 microns.");
        MeasurementColumns.add("Centroid_Y_calibrated", "Centroid Y in physical units; e.g. Y=20 px at 0.2 micron/px gives about 4 microns.");
        MeasurementColumns.add("Length_px", "Estimated major-axis or filament length in pixels; e.g. 15 px.");
        MeasurementColumns.add("Length_calibrated", "Physical length after calibration; e.g. 15 px at 0.1 micron/px = 1.5 microns.");
        MeasurementColumns.add("Length_unit", "Physical unit used for calibrated length.");
        MeasurementColumns.add("Orientation_deg", "Major-axis orientation: horizontal rightward axis = 0 degrees, vertical = 90 degrees.");
        MeasurementColumns.add("Mean_raw_intensity", "Mean source-image intensity inside the object.");
        MeasurementColumns.add("Min_raw_intensity", "Minimum source-image intensity inside the object.");
        MeasurementColumns.add("Max_raw_intensity", "Maximum source-image intensity inside the object.");
        MeasurementColumns.add("Integrated_raw_intensity", "Sum of source intensities inside the object; e.g. 10 pixels averaging 20 gives about 200.");
        MeasurementColumns.add("Mean_model_probability", "Mean segmentation probability inside the object; e.g. 0.90 means 90% average support.");
        MeasurementColumns.add("Length_method", "Algorithm used to estimate object length.");
        MeasurementColumns.add("FA_probability_threshold", "Focal-adhesion probability threshold used for this run.");
        MeasurementColumns.add("FA_minimum_area_micron2", "FA area cutoff; default 0.1 micron^2 (9 px at 0.108 micron/px). Smaller adhesions are excluded.");
        MeasurementColumns.add("FA_minimum_area_resolved_px", "FA cutoff converted with pixel area; e.g. 0.1 micron^2 at 0.1 x 0.1 micron/px resolves to 10 px.");
        MeasurementColumns.add("FA_marker_distance_px", "FA watershed seed spacing; increasing it tends to merge nearby adhesions.");
        MeasurementColumns.add("SF_probability_threshold", "Actin-filament probability threshold used for this run.");
        MeasurementColumns.add("SF_minimum_skeleton_length_micron", "SF length cutoff; default 1.5 microns. Shorter filaments are excluded.");
        MeasurementColumns.add("SF_minimum_skeleton_length_resolved_px", "SF cutoff converted with pixel size; e.g. 1.5 microns at 0.1 micron/px resolves to 15 px.");
    }
}

