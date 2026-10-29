package org.filadh.fiji.io;

import ij.ImagePlus;
import java.io.File;
import loci.formats.ImageReader;
import loci.plugins.BF;
import loci.plugins.in.ImporterOptions;

public final class BioFormatsLoader {
    public static final String SOURCE_PATH_PROPERTY = "FilAdh.SourcePath";
    public static final String SERIES_INDEX_PROPERTY = "FilAdh.SeriesIndex";
    public static final String SERIES_COUNT_PROPERTY = "FilAdh.SeriesCount";

    private BioFormatsLoader() {
    }

    public static ImagePlus[] open(File file) {
        if (file == null) {
            throw new IllegalArgumentException("Image file is null");
        }
        File absoluteFile = file.getAbsoluteFile();
        if (!absoluteFile.isFile()) {
            throw new IllegalArgumentException("Image file not found:\n" + absoluteFile.getAbsolutePath());
        }
        try {
            int series;
            ImporterOptions options = new ImporterOptions();
            options.setId(absoluteFile.getAbsolutePath());
            boolean lifFile = absoluteFile.getName().toLowerCase().endsWith(".lif");
            options.setOpenAllSeries(lifFile);
            if (lifFile) {
                int seriesCount = BioFormatsLoader.seriesCount(absoluteFile);
                options.clearSeries();
                for (series = 0; series < seriesCount; ++series) {
                    options.setSeriesOn(series, true);
                }
            }
            options.setSplitChannels(false);
            options.setSplitFocalPlanes(false);
            options.setSplitTimepoints(false);
            options.setAutoscale(false);
            options.setVirtual(false);
            options.setQuiet(true);
            ImagePlus[] images = BF.openImagePlus((ImporterOptions)options);
            if (images == null || images.length == 0) {
                throw new IllegalStateException("Bio-Formats returned no image for:\n" + absoluteFile.getAbsolutePath());
            }
            for (series = 0; series < images.length; ++series) {
                ImagePlus image = images[series];
                if (image == null) continue;
                image.setProperty(SOURCE_PATH_PROPERTY, (Object)absoluteFile.getAbsolutePath());
                image.setProperty(SERIES_INDEX_PROPERTY, (Object)Integer.toString(series + 1));
                image.setProperty(SERIES_COUNT_PROPERTY, (Object)Integer.toString(images.length));
            }
            return images;
        }
        catch (Exception ex) {
            throw new IllegalStateException("Bio-Formats could not open:\n" + absoluteFile.getAbsolutePath(), ex);
        }
    }

    private static int seriesCount(File file) throws Exception {
        try (ImageReader reader = new ImageReader();){
            reader.setId(file.getAbsolutePath());
            int n = Math.max(1, reader.getSeriesCount());
            return n;
        }
    }
}

