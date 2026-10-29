package org.filadh.fiji.results;

import ij.ImagePlus;
import ij.io.FileInfo;
import ij.measure.Calibration;
import java.io.BufferedInputStream;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import org.filadh.fiji.domain.PipelineSettings;
import org.filadh.fiji.runtime.ModelPaths;

public final class RunMetadata {
   public static final String PLUGIN_VERSION = "4.0";
   public static final String BUILD_MARKER = "AXIS_BCYX_POISSON50_FA_PERCENTILE_CLASSIFIER_2026-09-30";
   private static final String[] MODEL_FILES = new String[]{
      "fa_enhancement_jdll.pt", "fa_segmentation_jdll.pt", "sf_mask_tangent_jdll.pt", "filament_classifier_jdll.pt"
   };
   private final String runId;
   private final String startedAt;
   private final long startedMillis;
   private final String mode;
   private final PipelineSettings settings;
   private final RunMetadata.Source focalSource;
   private final RunMetadata.Source filamentSource;
   private final boolean processAllSeries;
   private final boolean processAllSlices;
   private final boolean processAllFrames;
   private final int totalJobs;
   private final List<RunMetadata.Model> models;
   private final List<RunMetadata.Job> jobs = new ArrayList<>();
   private String completedAt;
   private long durationMillis;
   private String status = "running";
   private String error;

   public RunMetadata(
      String var1,
      PipelineSettings var2,
      ImagePlus var3,
      int var4,
      int var5,
      int var6,
      ImagePlus var7,
      int var8,
      int var9,
      int var10,
      int var11,
      int var12,
      int var13,
      int var14,
      boolean var15,
      boolean var16,
      boolean var17,
      int var18
   ) {
      this.startedMillis = System.currentTimeMillis();
      this.startedAt = Instant.ofEpochMilli(this.startedMillis).toString();
      this.runId = timestamp(this.startedMillis);
      this.mode = var1;
      this.settings = var2.copy();
      this.focalSource = RunMetadata.Source.from(var3, var11, var12, var4, var5, var6, var2);
      this.filamentSource = RunMetadata.Source.from(var7, var13, var14, var8, var9, var10, var2);
      this.processAllSeries = var15;
      this.processAllSlices = var16;
      this.processAllFrames = var17;
      this.totalJobs = var18;
      this.models = describeModels();
   }

   public synchronized void recordSuccess(
      int var1, String var2, int var3, int var4, int var5, int var6, int var7, int var8, int var9, int var10, int var11, int var12, int var13, long var14
   ) {
      this.jobs.add(new RunMetadata.Job(var1, var2, var3, var4, var5, var6, var7, var8, var9, var10, var11, var12, var13, var14, "success", null));
   }

   public synchronized void recordFailure(int var1, int var2, int var3, int var4, int var5, int var6, int var7, int var8, int var9, long var10, Throwable var12) {
      this.jobs
         .add(
            new RunMetadata.Job(
               var1, null, var2, var3, var4, var5, var6, var7, var8, var9, 0, 0, 0, var10, "failed", var12 == null ? "Unknown failure" : var12.toString()
            )
         );
   }

   public synchronized void finish(String var1, Throwable var2) {
      long var3 = System.currentTimeMillis();
      this.completedAt = Instant.ofEpochMilli(var3).toString();
      this.durationMillis = var3 - this.startedMillis;
      this.status = var1 == null ? "unknown" : var1;
      this.error = var2 == null ? null : var2.toString();
   }

   public synchronized void save(File var1) {
      if (var1 == null) {
         throw new IllegalArgumentException("Metadata output directory is required");
      } else if (!var1.exists() && !var1.mkdirs()) {
         throw new IllegalStateException("Could not create metadata directory:\n" + var1.getAbsolutePath());
      } else {
         String var2 = this.toJson();
         writeUtf8(new File(var1, "run_metadata.json"), var2);
         writeUtf8(new File(var1, "run_metadata_" + this.runId + ".json"), var2);
      }
   }

   private synchronized String toJson() {
      StringBuilder var2 = new StringBuilder(16384);
      var2.append("{\n");
      field(var2, 1, "schema_version", "1.1", true);
      field(var2, 1, "run_id", this.runId, true);
      field(var2, 1, "status", this.status, true);
      field(var2, 1, "started_at_utc", this.startedAt, true);
      field(var2, 1, "completed_at_utc", this.completedAt, true);
      numberField(var2, 1, "duration_seconds", this.durationMillis / 1000.0, true);
      field(var2, 1, "error", this.error, true);
      field(var2, 1, "plugin_version", "4.0", true);
      field(var2, 1, "build_marker", "AXIS_BCYX_POISSON50_FA_PERCENTILE_CLASSIFIER_2026-09-30", true);
      field(var2, 1, "processing_mode", this.mode, true);
      booleanField(var2, 1, "process_all_series", this.processAllSeries, true);
      booleanField(var2, 1, "process_all_z_slices", this.processAllSlices, true);
      booleanField(var2, 1, "process_all_t_frames", this.processAllFrames, true);
      numberField(var2, 1, "expected_jobs", this.totalJobs, true);
      numberField(var2, 1, "completed_job_records", this.jobs.size(), true);
      indent(var2, 1).append("\"parameters\": {\n");
      numberField(var2, 2, "fa_probability_threshold", this.settings.faThreshold, true);
      numberField(var2, 2, "fa_minimum_area_micron2", this.settings.faMinimumAreaMicron2, true);
      numberField(var2, 2, "fa_marker_distance_micron", this.settings.faMarkerDistanceMicron, true);
      RunMetadata.Source var3 = this.focalSource != null ? this.focalSource : this.filamentSource;
      if (var3 != null && Double.isFinite(var3.pixelWidth) && var3.pixelWidth > 0.0 && Double.isFinite(var3.pixelHeight) && var3.pixelHeight > 0.0) {
         int var4 = Math.max(1, (int)Math.rint(this.settings.faMarkerDistanceMicron / Math.sqrt(var3.pixelWidth * var3.pixelHeight)));
         numberField(var2, 2, "fa_marker_distance_px", var4, true);
      }

      numberField(var2, 2, "sf_probability_threshold", this.settings.sfThreshold, true);
      numberField(var2, 2, "sf_minimum_skeleton_length_micron", this.settings.sfMinimumSkeletonLengthMicron, true);
      booleanField(var2, 2, "show_intermediate_outputs", this.settings.showIntermediate, true);
      booleanField(var2, 2, "open_roi_managers", this.settings.openRoiReview, true);
      booleanField(var2, 2, "manual_pixel_size_override", this.settings.useManualPixelSize, true);
      numberField(var2, 2, "manual_pixel_width_micron", this.settings.manualPixelWidthMicron, true);
      numberField(var2, 2, "manual_pixel_height_micron", this.settings.manualPixelHeightMicron, true);
      booleanField(var2, 2, "show_fa_context_in_classification", this.settings.showFaContextInClassification, true);
      booleanField(var2, 2, "classify_filaments", this.settings.classifyInAll, false);
      indent(var2, 1).append("},\n");
      indent(var2, 1).append("\"measurement_definitions\": {\n");
      field(var2, 2, "fa_length", "Second-moment major-axis length", true);
      field(var2, 2, "fa_orientation", "Major-axis angle in [0,180) degrees from +X", true);
      field(var2, 2, "sf_length", "Extent along the mean undirected model tangent", true);
      field(var2, 2, "sf_orientation", "Calibrated major-axis angle in [0,180) degrees; horizontal (+X) is 0 degrees", true);
      field(var2, 2, "calibrated_area", "Area_px multiplied by pixel_width and pixel_height", true);
      field(var2, 2, "classification_probability", "Mean per-pixel softmax probability over each filament object", false);
      indent(var2, 1).append("},\n");
      indent(var2, 1).append("\"class_legend\": {\n");
      field(var2, 2, "0", "Background", true);
      field(var2, 2, "1", "Dorsal", true);
      field(var2, 2, "2", "Ventral", true);
      field(var2, 2, "3", "Peripheral", false);
      indent(var2, 1).append("},\n");
      indent(var2, 1).append("\"inputs\": {\n");
      indent(var2, 2).append("\"focal_adhesion\": ");
      appendSource(var2, this.focalSource, 2);
      var2.append(",\n");
      indent(var2, 2).append("\"filament\": ");
      appendSource(var2, this.filamentSource, 2);
      var2.append('\n');
      indent(var2, 1).append("},\n");
      indent(var2, 1).append("\"models\": [\n");

      for (int var1 = 0; var1 < this.models.size(); var1++) {
         appendModel(var2, this.models.get(var1), 2);
         var2.append(var1 + 1 < this.models.size() ? ",\n" : "\n");
      }

      indent(var2, 1).append("],\n");
      indent(var2, 1).append("\"jobs\": [\n");

      for (int var5 = 0; var5 < this.jobs.size(); var5++) {
         appendJob(var2, this.jobs.get(var5), 2);
         var2.append(var5 + 1 < this.jobs.size() ? ",\n" : "\n");
      }

      indent(var2, 1).append("]\n");
      var2.append("}\n");
      return var2.toString();
   }

   private static void appendSource(StringBuilder var0, RunMetadata.Source var1, int var2) {
      if (var1 == null) {
         var0.append("null");
      } else {
         var0.append("{\n");
         field(var0, var2 + 1, "title", var1.title, true);
         field(var0, var2 + 1, "source_path", var1.path, true);
         numberField(var0, var2 + 1, "width_px", var1.width, true);
         numberField(var0, var2 + 1, "height_px", var1.height, true);
         numberField(var0, var2 + 1, "bit_depth", var1.bitDepth, true);
         numberField(var0, var2 + 1, "channels", var1.channels, true);
         numberField(var0, var2 + 1, "z_slices", var1.slices, true);
         numberField(var0, var2 + 1, "t_frames", var1.frames, true);
         numberField(var0, var2 + 1, "selected_series", var1.selectedSeries, true);
         numberField(var0, var2 + 1, "series_count", var1.seriesCount, true);
         numberField(var0, var2 + 1, "selected_channel", var1.selectedChannel, true);
         numberField(var0, var2 + 1, "selected_z", var1.selectedSlice, true);
         numberField(var0, var2 + 1, "selected_t", var1.selectedFrame, true);
         numberField(var0, var2 + 1, "pixel_width", var1.pixelWidth, true);
         numberField(var0, var2 + 1, "pixel_height", var1.pixelHeight, true);
         numberField(var0, var2 + 1, "full_width_micron", var1.pixelWidth * var1.width, true);
         numberField(var0, var2 + 1, "full_height_micron", var1.pixelHeight * var1.height, true);
         numberField(var0, var2 + 1, "fa_minimum_area_resolved_px", var1.faMinimumAreaPixels, true);
         numberField(var0, var2 + 1, "sf_minimum_skeleton_length_resolved_px", var1.sfMinimumLengthPixels, true);
         numberField(var0, var2 + 1, "pixel_depth", var1.pixelDepth, true);
         field(var0, var2 + 1, "spatial_unit", var1.unit, true);
         numberField(var0, var2 + 1, "frame_interval", var1.frameInterval, true);
         field(var0, var2 + 1, "time_unit", var1.timeUnit, false);
         indent(var0, var2).append('}');
      }
   }

   private static void appendModel(StringBuilder var0, RunMetadata.Model var1, int var2) {
      indent(var0, var2).append("{\n");
      field(var0, var2 + 1, "file", var1.fileName, true);
      field(var0, var2 + 1, "path", var1.path, true);
      numberField(var0, var2 + 1, "bytes", var1.bytes, true);
      field(var0, var2 + 1, "sha256", var1.sha256, true);
      field(var0, var2 + 1, "modified_at_utc", var1.modifiedAt, false);
      indent(var0, var2).append('}');
   }

   private static void appendJob(StringBuilder var0, RunMetadata.Job var1, int var2) {
      indent(var0, var2).append("{\n");
      numberField(var0, var2 + 1, "job_index", var1.index, true);
      field(var0, var2 + 1, "status", var1.status, true);
      field(var0, var2 + 1, "error", var1.error, true);
      numberField(var0, var2 + 1, "duration_seconds", var1.elapsedMillis / 1000.0, true);
      field(var0, var2 + 1, "output_base_name", var1.outputBaseName, true);
      numberField(var0, var2 + 1, "focal_series", var1.focalSeries, true);
      numberField(var0, var2 + 1, "focal_channel", var1.focalChannel, true);
      numberField(var0, var2 + 1, "focal_z", var1.focalSlice, true);
      numberField(var0, var2 + 1, "focal_t", var1.focalFrame, true);
      numberField(var0, var2 + 1, "filament_series", var1.filamentSeries, true);
      numberField(var0, var2 + 1, "filament_channel", var1.filamentChannel, true);
      numberField(var0, var2 + 1, "filament_z", var1.filamentSlice, true);
      numberField(var0, var2 + 1, "filament_t", var1.filamentFrame, true);
      numberField(var0, var2 + 1, "focal_adhesion_objects", var1.focalObjects, true);
      numberField(var0, var2 + 1, "filament_objects", var1.filamentObjects, true);
      numberField(var0, var2 + 1, "classified_objects", var1.classifiedObjects, false);
      indent(var0, var2).append('}');
   }

   private static List<RunMetadata.Model> describeModels() {
      ArrayList var0 = new ArrayList();

      for (String var4 : MODEL_FILES) {
         File var5 = ModelPaths.resolve(var4);
         var0.add(
            new RunMetadata.Model(
               var4,
               var5.getAbsolutePath(),
               var5.isFile() ? var5.length() : 0L,
               var5.isFile() ? sha256(var5) : null,
               var5.isFile() ? Instant.ofEpochMilli(var5.lastModified()).toString() : null
            )
         );
      }

      return var0;
   }

   private static String sha256(File var0) {
      try {
         MessageDigest var1 = MessageDigest.getInstance("SHA-256");
         BufferedInputStream var2 = new BufferedInputStream(new FileInputStream(var0));

         try {
            byte[] var4 = new byte[1048576];

            int var3;
            while ((var3 = var2.read(var4)) >= 0) {
               if (var3 > 0) {
                  var1.update(var4, 0, var3);
               }
            }
         } catch (Throwable var8) {
            try {
               var2.close();
            } catch (Throwable var7) {
               var8.addSuppressed(var7);
            }

            throw var8;
         }

         var2.close();
         StringBuilder var11 = new StringBuilder(64);

         for (byte var6 : var1.digest()) {
            var11.append(String.format(Locale.ROOT, "%02x", var6 & 255));
         }

         return var11.toString();
      } catch (IOException var9) {
         return "unavailable: " + var9.getMessage();
      } catch (NoSuchAlgorithmException var10) {
         return "unavailable: SHA-256 not supported";
      }
   }

   private static String sourcePath(ImagePlus var0) {
      if (var0 == null) {
         return null;
      } else {
         Object var1 = var0.getProperty("FilAdh.SourcePath");
         if (var1 != null) {
            return var1.toString();
         } else {
            FileInfo var2 = var0.getOriginalFileInfo();
            if (var2 == null) {
               return null;
            } else if (var2.directory != null && var2.fileName != null) {
               return new File(var2.directory, var2.fileName).getAbsolutePath();
            } else {
               return var2.url != null ? var2.url : var2.fileName;
            }
         }
      }
   }

   private static void writeUtf8(File var0, String var1) {
      try {
         BufferedWriter var2 = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(var0), StandardCharsets.UTF_8));

         try {
            var2.write(var1);
         } catch (Throwable var6) {
            try {
               var2.close();
            } catch (Throwable var5) {
               var6.addSuppressed(var5);
            }

            throw var6;
         }

         var2.close();
      } catch (IOException var7) {
         throw new IllegalStateException("Could not save run metadata:\n" + var0.getAbsolutePath(), var7);
      }
   }

   private static String timestamp(long var0) {
      SimpleDateFormat var2 = new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.ROOT);
      var2.setTimeZone(TimeZone.getTimeZone("UTC"));
      return var2.format(new Date(var0));
   }

   private static StringBuilder indent(StringBuilder var0, int var1) {
      for (int var2 = 0; var2 < var1; var2++) {
         var0.append("  ");
      }

      return var0;
   }

   private static void field(StringBuilder var0, int var1, String var2, String var3, boolean var4) {
      indent(var0, var1).append(quote(var2)).append(": ").append(var3 == null ? "null" : quote(var3));
      if (var4) {
         var0.append(',');
      }

      var0.append('\n');
   }

   private static void numberField(StringBuilder var0, int var1, String var2, double var3, boolean var5) {
      indent(var0, var1).append(quote(var2)).append(": ").append(Double.isFinite(var3) ? Double.toString(var3) : "null");
      if (var5) {
         var0.append(',');
      }

      var0.append('\n');
   }

   private static void booleanField(StringBuilder var0, int var1, String var2, boolean var3, boolean var4) {
      indent(var0, var1).append(quote(var2)).append(": ").append(var3);
      if (var4) {
         var0.append(',');
      }

      var0.append('\n');
   }

   private static String quote(String var0) {
      StringBuilder var1 = new StringBuilder("\"");

      for (int var2 = 0; var2 < var0.length(); var2++) {
         char var3 = var0.charAt(var2);
         switch (var3) {
            case '\b':
               var1.append("\\b");
               break;
            case '\t':
               var1.append("\\t");
               break;
            case '\n':
               var1.append("\\n");
               break;
            case '\f':
               var1.append("\\f");
               break;
            case '\r':
               var1.append("\\r");
               break;
            case '"':
               var1.append("\\\"");
               break;
            case '\\':
               var1.append("\\\\");
               break;
            default:
               if (var3 < ' ') {
                  var1.append(String.format(Locale.ROOT, "\\u%04x", Integer.valueOf(var3)));
               } else {
                  var1.append(var3);
               }
         }
      }

      return var1.append('"').toString();
   }

   private static final class Job {
      private final int index;
      private final String outputBaseName;
      private final int focalSeries;
      private final int focalChannel;
      private final int focalSlice;
      private final int focalFrame;
      private final int filamentSeries;
      private final int filamentChannel;
      private final int filamentSlice;
      private final int filamentFrame;
      private final int focalObjects;
      private final int filamentObjects;
      private final int classifiedObjects;
      private final long elapsedMillis;
      private final String status;
      private final String error;

      private Job(
         int var1,
         String var2,
         int var3,
         int var4,
         int var5,
         int var6,
         int var7,
         int var8,
         int var9,
         int var10,
         int var11,
         int var12,
         int var13,
         long var14,
         String var16,
         String var17
      ) {
         this.index = var1;
         this.outputBaseName = var2;
         this.focalSeries = var3;
         this.focalChannel = var4;
         this.focalSlice = var5;
         this.focalFrame = var6;
         this.filamentSeries = var7;
         this.filamentChannel = var8;
         this.filamentSlice = var9;
         this.filamentFrame = var10;
         this.focalObjects = var11;
         this.filamentObjects = var12;
         this.classifiedObjects = var13;
         this.elapsedMillis = var14;
         this.status = var16;
         this.error = var17;
      }
   }

   private static final class Model {
      private final String fileName;
      private final String path;
      private final long bytes;
      private final String sha256;
      private final String modifiedAt;

      private Model(String var1, String var2, long var3, String var5, String var6) {
         this.fileName = var1;
         this.path = var2;
         this.bytes = var3;
         this.sha256 = var5;
         this.modifiedAt = var6;
      }
   }

   private static final class Source {
      private final String title;
      private final String path;
      private final int width;
      private final int height;
      private final int bitDepth;
      private final int channels;
      private final int slices;
      private final int frames;
      private final int selectedSeries;
      private final int seriesCount;
      private final int selectedChannel;
      private final int selectedSlice;
      private final int selectedFrame;
      private final double pixelWidth;
      private final double pixelHeight;
      private final double pixelDepth;
      private final String unit;
      private final double frameInterval;
      private final String timeUnit;
      private final int faMinimumAreaPixels;
      private final int sfMinimumLengthPixels;

      private Source(ImagePlus var1, int var2, int var3, int var4, int var5, int var6, PipelineSettings var7) {
         PhysicalCalibration var8 = PhysicalCalibration.require(var1, var7);
         Calibration var9 = ScientificMeasurements.safeCalibration(var1);
         this.title = var1.getTitle();
         this.path = RunMetadata.sourcePath(var1);
         this.width = var1.getWidth();
         this.height = var1.getHeight();
         this.bitDepth = var1.getBitDepth();
         this.channels = var1.getNChannels();
         this.slices = var1.getNSlices();
         this.frames = var1.getNFrames();
         this.selectedSeries = var2;
         this.seriesCount = var3;
         this.selectedChannel = var4;
         this.selectedSlice = var5;
         this.selectedFrame = var6;
         this.pixelWidth = var9.pixelWidth;
         this.pixelHeight = var9.pixelHeight;
         this.pixelDepth = var9.pixelDepth;
         this.unit = var9.getUnit();
         this.frameInterval = var9.frameInterval;
         this.timeUnit = var9.getTimeUnit();
         this.faMinimumAreaPixels = var8.areaThresholdPixels(var7.faMinimumAreaMicron2);
         this.sfMinimumLengthPixels = var8.lengthThresholdPixels(var7.sfMinimumSkeletonLengthMicron);
      }

      private static RunMetadata.Source from(ImagePlus var0, int var1, int var2, int var3, int var4, int var5, PipelineSettings var6) {
         return var0 == null ? null : new RunMetadata.Source(var0, var1, var2, var3, var4, var5, var6);
      }
   }
}
