package org.filadh.fiji.v41;

import ij.IJ;
import ij.ImagePlus;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import static org.junit.jupiter.api.Assertions.*;
import loci.plugins.BF;

@EnabledIfSystemProperty(named = "filadh.nativeTests", matches = "true")
class NativeWorkflowTest {
    private static final int WIDTH = 1600;
    private static final int HEIGHT = 1600;
    private static final int CHANNELS = 4;
    private static final String INPUT_NAME = "hela_data1_x60_4Channel016.nd2";
    private static final String EXPECTED_INPUT_SHA256 =
            "714d4b9b64203d1cd78cb039b1e5cd02691b4fed6484b1859e7f3fd11e674406";

    @Test
    void completeNd2SegmentationAndClassification() throws Exception {
        Path sample = Path.of(System.getProperty("filadh.sample", ""));
        assertTrue(Files.isRegularFile(sample), "The pinned full-resolution ND2 must be downloaded");
        assertEquals(INPUT_NAME, sample.getFileName().toString());
        assertEquals(EXPECTED_INPUT_SHA256, fileSha256(sample), "Downloaded ND2 checksum");

        ImagePlus[] series = BF.openImagePlus(sample.toString());
        assertNotNull(series, "Bio-Formats must return the ND2 series");
        assertEquals(1, series.length, "The selected ND2 must contain exactly one series");
        ImagePlus source = series[0];
        assertNotNull(source);
        assertEquals(WIDTH, source.getWidth(), "Use the complete image width");
        assertEquals(HEIGHT, source.getHeight(), "Use the complete image height");
        assertEquals(CHANNELS, source.getNChannels());
        assertEquals(1, source.getNSlices());
        assertEquals(1, source.getNFrames());
        assertEquals(16, source.getBitDepth());
        assertEquals(CHANNELS, source.getStackSize());
        assertEquals(0.108333333333333, source.getCalibration().pixelWidth, 1e-6);
        assertEquals(0.108333333333333, source.getCalibration().pixelHeight, 1e-6);
        assertNull(source.getRoi(), "No crop or ROI may be applied before analysis");

        Path root = Files.createDirectories(NativeStressTest.ROOT.resolve("real-ND2"));
        writeInputMetadata(root.resolve("ci-input/input-metadata.json"), sample, source);
        try {
            RunConfig segmentation = new RunConfig();
            segmentation.image = source;
            segmentation.output = root.resolve("segmentation").toFile();
            segmentation.faChannel = 3;
            segmentation.sfChannel = 2;
            segmentation.allZ = segmentation.allT = segmentation.allSeries = false;
            segmentation.t = 1;
            segmentation.z = 1;
            segmentation.review = false;

            File run = new BatchEngine(null, message -> {}).run(segmentation);
            File folder = new File(run, ResultPaths.stem(source.getTitle()));
            assertTrue(folder.isDirectory(), "Segmentation output folder must exist");
            assertFalse(new File(folder, "Z1_T1").exists(), "The single full plane must not be tiled");
            assertTrue(new File(folder, "SF_classification.csv").isFile());
            OutputBundle.Entry saved = new OutputBundle.Entry(folder);
            assertTrue(saved.complete(), "The full-plane segmentation bundle must be complete");
            assertTrue(saved.covers(1, 1, 1), "The saved bundle must cover Z1/T1");

            ImagePlus sf = IJ.openImage(new File(folder, "SF_labels.tif").toString());
            ImagePlus fa = IJ.openImage(new File(folder, "FA_labels.tif").toString());
            assertNotNull(sf);
            assertNotNull(fa);
            try {
                ClassifierEngine.Input[] inputs = {
                    new ClassifierEngine.Input(new ImagePlus[]{source}, null, 2, ""),
                    new ClassifierEngine.Input(new ImagePlus[]{sf}, null, 1, ""),
                    new ClassifierEngine.Input(new ImagePlus[]{fa}, null, 1, "")
                };
                RunConfig classifier = new RunConfig();
                classifier.output = root.resolve("classifier").toFile();
                classifier.allZ = classifier.allT = classifier.allSeries = false;
                classifier.t = 1;
                classifier.z = 1;
                classifier.review = false;

                File classifierOut = new ClassifierEngine(null, message -> {}).run(inputs, classifier);
                Path classifierMetadata = new File(classifierOut, "classifier_run_metadata.json").toPath();
                assertTrue(Files.isRegularFile(classifierMetadata));
                String report = Files.readString(classifierMetadata);
                assertTrue(report.contains("\"status\":\"completed\""));
                assertTrue(report.contains("\"planes_classified\":1"));
            } finally {
                sf.flush();
                fa.flush();
            }
            NativeStressTest.sample("complete-nd2-1600x1600");
        } finally {
            source.flush();
        }
    }

    private static void writeInputMetadata(Path path, Path sample, ImagePlus image) throws Exception {
        Files.createDirectories(path.getParent());
        String json = String.format(Locale.ROOT, """
                {
                  "source_filename": "%s",
                  "source_file_sha256": "%s",
                  "source_file_bytes": %d,
                  "pixel_sha256": "%s",
                  "width": %d,
                  "height": %d,
                  "channels": %d,
                  "z_slices": %d,
                  "time_frames": %d,
                  "bit_depth": %d,
                  "pixel_width_um": %.15g,
                  "pixel_height_um": %.15g,
                  "full_resolution": true,
                  "crop_applied": false
                }
                """,
                sample.getFileName(), fileSha256(sample), Files.size(sample), pixelSha256(image),
                image.getWidth(), image.getHeight(), image.getNChannels(), image.getNSlices(),
                image.getNFrames(), image.getBitDepth(), image.getCalibration().pixelWidth,
                image.getCalibration().pixelHeight);
        Files.writeString(path, json);
    }

    private static String fileSha256(Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(path)) {
            byte[] buffer = new byte[1024 * 1024];
            int count;
            while ((count = input.read(buffer)) >= 0) {
                digest.update(buffer, 0, count);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static String pixelSha256(ImagePlus image) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (int plane = 1; plane <= image.getStackSize(); plane++) {
            Object pixels = image.getStack().getProcessor(plane).getPixels();
            assertInstanceOf(short[].class, pixels, "The source ND2 must decode as 16-bit pixels");
            short[] values = (short[]) pixels;
            byte[] canonical = new byte[values.length * 2];
            for (int i = 0; i < values.length; i++) {
                canonical[i * 2] = (byte) values[i];
                canonical[i * 2 + 1] = (byte) (values[i] >>> 8);
            }
            digest.update(canonical);
        }
        return HexFormat.of().formatHex(digest.digest());
    }
}

