package org.filadh.fiji.results;

import ij.ImagePlus;
import ij.measure.Calibration;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.filadh.fiji.domain.PipelineSettings;

public final class PhysicalCalibration {
    public static final String PIXEL_WIDTH_MICRON_PROPERTY = "FilAdh.PixelWidthMicron";
    public static final String PIXEL_HEIGHT_MICRON_PROPERTY = "FilAdh.PixelHeightMicron";
    public static final String FULL_WIDTH_MICRON_PROPERTY = "FilAdh.FullImageWidthMicron";
    public static final String FULL_HEIGHT_MICRON_PROPERTY = "FilAdh.FullImageHeightMicron";
    private static final Pattern INFO_VALUE = Pattern.compile("(?im)^\\s*%s\\s*=\\s*([-+0-9.eE]+)\\s*(?:[\\u00b5\\u03bcmu]+m|microns?)?\\s*$");
    public final double pixelWidthMicron;
    public final double pixelHeightMicron;
    public final String source;

    private PhysicalCalibration(double d, double d2, String string) {
        this.pixelWidthMicron = d;
        this.pixelHeightMicron = d2;
        this.source = string;
    }

    public static PhysicalCalibration require(ImagePlus imagePlus) {
        double d;
        if (imagePlus == null) {
            throw new IllegalArgumentException("Image is required to resolve physical calibration");
        }
        double d2 = PhysicalCalibration.positiveProperty(imagePlus, PIXEL_WIDTH_MICRON_PROPERTY);
        double d3 = PhysicalCalibration.positiveProperty(imagePlus, PIXEL_HEIGHT_MICRON_PROPERTY);
        if (PhysicalCalibration.isPositive(d2) || PhysicalCalibration.isPositive(d3)) {
            double d4 = PhysicalCalibration.isPositive(d2) ? d2 : d3;
            double d5 = PhysicalCalibration.isPositive(d3) ? d3 : d2;
            return PhysicalCalibration.apply(imagePlus, d4, d5, "explicit FilAdh pixel-size properties");
        }
        double d6 = PhysicalCalibration.positiveProperty(imagePlus, FULL_WIDTH_MICRON_PROPERTY);
        double d7 = PhysicalCalibration.positiveProperty(imagePlus, FULL_HEIGHT_MICRON_PROPERTY);
        if (PhysicalCalibration.isPositive(d6) || PhysicalCalibration.isPositive(d7)) {
            double d8 = PhysicalCalibration.isPositive(d6) ? d6 / (double)imagePlus.getWidth() : Double.NaN;
            double d9 = PhysicalCalibration.isPositive(d7) ? d7 / (double)imagePlus.getHeight() : Double.NaN;
            double d10 = d9;
            if (!PhysicalCalibration.isPositive(d8)) {
                d8 = d9;
            }
            if (!PhysicalCalibration.isPositive(d9)) {
                d9 = d8;
            }
            return PhysicalCalibration.apply(imagePlus, d8, d9, "full image dimensions divided by pixel dimensions");
        }
        Calibration calibration = imagePlus.getCalibration();
        if (calibration != null && PhysicalCalibration.isPositive(d = PhysicalCalibration.micronFactor(calibration.getUnit())) && PhysicalCalibration.isPositive(calibration.pixelWidth) && PhysicalCalibration.isPositive(calibration.pixelHeight)) {
            return PhysicalCalibration.apply(imagePlus, calibration.pixelWidth * d, calibration.pixelHeight * d, "ImageJ/Bio-Formats calibration");
        }
        String string = PhysicalCalibration.stringProperty(imagePlus, "Info");
        double d11 = PhysicalCalibration.firstInfoValue(string, "PhysicalSizeX", "PixelWidth", "dCalibration");
        double d12 = PhysicalCalibration.firstInfoValue(string, "PhysicalSizeY", "PixelHeight", "dCalibration");
        if (PhysicalCalibration.isPositive(d11) || PhysicalCalibration.isPositive(d12)) {
            double d13 = PhysicalCalibration.isPositive(d11) ? d11 : d12;
            double d14 = PhysicalCalibration.isPositive(d12) ? d12 : d11;
            return PhysicalCalibration.apply(imagePlus, d13, d14, "embedded microscopy metadata");
        }
        throw new IllegalArgumentException("No physical XY calibration was found for '" + imagePlus.getTitle() + "'. Set Image > Properties pixel width/height with a physical unit, or set " + FULL_WIDTH_MICRON_PROPERTY + " and " + FULL_HEIGHT_MICRON_PROPERTY + " to the full field dimensions in micrometres. FilAdh will not silently treat pixels as micrometres.");
    }

    public static PhysicalCalibration require(ImagePlus imagePlus, PipelineSettings pipelineSettings) {
        if (imagePlus == null) {
            throw new IllegalArgumentException("Image is required to resolve physical calibration");
        }
        if (pipelineSettings != null && pipelineSettings.useManualPixelSize) {
            if (!PhysicalCalibration.isPositive(pipelineSettings.manualPixelWidthMicron) || !PhysicalCalibration.isPositive(pipelineSettings.manualPixelHeightMicron)) {
                throw new IllegalArgumentException("Manual pixel width and height must both be greater than zero micrometres per pixel");
            }
            return PhysicalCalibration.apply(imagePlus, pipelineSettings.manualPixelWidthMicron, pipelineSettings.manualPixelHeightMicron, "manual FilAdh run calibration");
        }
        return PhysicalCalibration.require(imagePlus);
    }

    public int areaThresholdPixels(double d) {
        if (!PhysicalCalibration.isPositive(d)) {
            throw new IllegalArgumentException("FA minimum area must be greater than zero micrometres squared");
        }
        return Math.max(1, (int)Math.ceil(d / (this.pixelWidthMicron * this.pixelHeightMicron)));
    }

    public int lengthThresholdPixels(double d) {
        if (!PhysicalCalibration.isPositive(d)) {
            throw new IllegalArgumentException("Filament minimum length must be greater than zero micrometres");
        }
        double d2 = Math.sqrt(this.pixelWidthMicron * this.pixelHeightMicron);
        return Math.max(1, (int)Math.ceil(d / d2));
    }

    public int markerDistancePixels(double d) {
        if (!PhysicalCalibration.isPositive(d)) {
            throw new IllegalArgumentException("FA watershed spacing must be greater than zero micrometres");
        }
        double d2 = Math.sqrt(this.pixelWidthMicron * this.pixelHeightMicron);
        return Math.max(1, (int)Math.rint(d / d2));
    }

    public void filterAreas(int[] nArray, double d) {
        int n;
        int n2;
        if (nArray == null) {
            return;
        }
        int n3 = 0;
        for (int n4 : nArray) {
            n3 = Math.max(n3, n4);
        }
        int[] nArray2 = new int[n3 + 1];
        int[] nArray3 = nArray;
        int n5 = nArray3.length;
        for (n2 = 0; n2 < n5; ++n2) {
            int n4;
            n = nArray3[n2];
            if (n <= 0 || n >= nArray2.length) continue;
            n4 = n;
            nArray2[n4] = nArray2[n4] + 1;
        }
        double d2 = this.pixelWidthMicron * this.pixelHeightMicron;
        for (n2 = 0; n2 < nArray.length; ++n2) {
            n = nArray[n2];
            if (n <= 0 || n >= nArray2.length || !((double)nArray2[n] * d2 < d)) continue;
            nArray[n2] = 0;
        }
    }

    public void filterFilamentLengths(int[] nArray, float[] fArray, int n, int n2, double d) {
        double d2;
        int n3;
        int n4;
        int n5;
        if (nArray == null || fArray == null || nArray.length != n * n2) {
            return;
        }
        int n6 = 0;
        for (int dArray22 : nArray) {
            n6 = Math.max(n6, dArray22);
        }
        double[] dArray = new double[n6 + 1];
        double[] dArray2 = new double[n6 + 1];
        int[] nArray2 = new int[n6 + 1];
        for (int dArray22 = 0; dArray22 < nArray.length && dArray22 < fArray.length; ++dArray22) {
            double dArray3;
            n5 = nArray[dArray22];
            if (n5 <= 0 || n5 >= nArray2.length || !Double.isFinite(dArray3 = (double)fArray[dArray22])) continue;
            int d4 = n5;
            nArray2[d4] = nArray2[d4] + 1;
            int n7 = n5;
            dArray[n7] = dArray[n7] + Math.cos(2.0 * dArray3);
            int n8 = n5;
            dArray2[n8] = dArray2[n8] + Math.sin(2.0 * dArray3);
        }
        double[] dArray3 = new double[n6 + 1];
        double[] dArray4 = new double[n6 + 1];
        Arrays.fill(dArray3, Double.POSITIVE_INFINITY);
        Arrays.fill(dArray4, Double.NEGATIVE_INFINITY);
        for (n4 = 0; n4 < n2; ++n4) {
            for (n3 = 0; n3 < n; ++n3) {
                int d5 = n4 * n + n3;
                n5 = nArray[d5];
                if (n5 <= 0 || n5 >= nArray2.length || nArray2[n5] == 0) continue;
                for (d2 = 0.5 * Math.atan2(dArray2[n5], dArray[n5]); d2 < 0.0; d2 += Math.PI) {
                }
                while (d2 >= Math.PI) {
                    d2 -= Math.PI;
                }
                double d3 = ((double)n3 + 0.5) * this.pixelWidthMicron * Math.cos(d2) + ((double)n4 + 0.5) * this.pixelHeightMicron * Math.sin(d2);
                dArray3[n5] = Math.min(dArray3[n5], d3);
                dArray4[n5] = Math.max(dArray4[n5], d3);
            }
        }
        for (n4 = 0; n4 < nArray.length; ++n4) {
            n3 = nArray[n4];
            if (n3 <= 0 || n3 >= nArray2.length) continue;
            if (nArray2[n3] == 0 || !Double.isFinite(dArray3[n3]) || !Double.isFinite(dArray4[n3])) {
                nArray[n4] = 0;
                continue;
            }
            double d4 = 0.5 * Math.atan2(dArray2[n3], dArray[n3]);
            d2 = dArray4[n3] - dArray3[n3] + Math.abs(this.pixelWidthMicron * Math.cos(d4)) + Math.abs(this.pixelHeightMicron * Math.sin(d4));
            if (!(d2 < d)) continue;
            nArray[n4] = 0;
        }
    }

    private static PhysicalCalibration apply(ImagePlus imagePlus, double d, double d2, String string) {
        if (!PhysicalCalibration.isPositive(d) || !PhysicalCalibration.isPositive(d2)) {
            throw new IllegalArgumentException("Invalid physical pixel size for '" + imagePlus.getTitle() + "'");
        }
        Calibration calibration = imagePlus.getCalibration();
        Calibration calibration2 = calibration == null ? new Calibration() : calibration.copy();
        double d3 = calibration == null ? Double.NaN : PhysicalCalibration.micronFactor(calibration.getUnit());
        double d4 = d3;
        if (calibration != null && PhysicalCalibration.isPositive(d3) && PhysicalCalibration.isPositive(calibration.pixelDepth)) {
            calibration2.pixelDepth = calibration.pixelDepth * d3;
        }
        calibration2.pixelWidth = d;
        calibration2.pixelHeight = d2;
        calibration2.setUnit("micron");
        imagePlus.setCalibration(calibration2);
        imagePlus.setProperty(PIXEL_WIDTH_MICRON_PROPERTY, (Object)Double.toString(d));
        imagePlus.setProperty(PIXEL_HEIGHT_MICRON_PROPERTY, (Object)Double.toString(d2));
        imagePlus.setProperty(FULL_WIDTH_MICRON_PROPERTY, (Object)Double.toString(d * (double)imagePlus.getWidth()));
        imagePlus.setProperty(FULL_HEIGHT_MICRON_PROPERTY, (Object)Double.toString(d2 * (double)imagePlus.getHeight()));
        return new PhysicalCalibration(d, d2, string);
    }

    private static double positiveProperty(ImagePlus imagePlus, String string) {
        Object object = imagePlus.getProperty(string);
        if (object == null) {
            return Double.NaN;
        }
        try {
            double d = object instanceof Number ? ((Number)object).doubleValue() : Double.parseDouble(object.toString().trim().replace(',', '.'));
            return PhysicalCalibration.isPositive(d) ? d : Double.NaN;
        }
        catch (RuntimeException runtimeException) {
            return Double.NaN;
        }
    }

    private static String stringProperty(ImagePlus imagePlus, String string) {
        Object object = imagePlus.getProperty(string);
        return object == null ? null : object.toString();
    }

    private static double firstInfoValue(String string, String ... stringArray) {
        if (string == null) {
            return Double.NaN;
        }
        for (String string2 : stringArray) {
            Matcher matcher = Pattern.compile(String.format(INFO_VALUE.pattern(), Pattern.quote(string2))).matcher(string);
            if (!matcher.find()) continue;
            try {
                double d = Double.parseDouble(matcher.group(1).replace(',', '.'));
                if (!PhysicalCalibration.isPositive(d)) continue;
                return d;
            }
            catch (RuntimeException runtimeException) {
                // empty catch block
            }
        }
        return Double.NaN;
    }

    private static double micronFactor(String string) {
        if (string == null) {
            return Double.NaN;
        }
        String string2 = string.trim().toLowerCase(Locale.ROOT).replace('\u03bc', '\u00b5').replace(" ", "");
        if (string2.equals("micron") || string2.equals("microns") || string2.equals("micrometer") || string2.equals("micrometers") || string2.equals("micrometre") || string2.equals("micrometres") || string2.equals("um") || string2.equals("\u00b5m")) {
            return 1.0;
        }
        if (string2.equals("nm") || string2.startsWith("nanomet")) {
            return 0.001;
        }
        if (string2.equals("mm") || string2.startsWith("millimet")) {
            return 1000.0;
        }
        if (string2.equals("cm") || string2.startsWith("centimet")) {
            return 10000.0;
        }
        if (string2.equals("m") || string2.equals("meter") || string2.equals("metre")) {
            return 1000000.0;
        }
        if (string2.equals("inch") || string2.equals("inches") || string2.equals("in")) {
            return 25400.0;
        }
        return Double.NaN;
    }

    private static boolean isPositive(double d) {
        return Double.isFinite(d) && d > 0.0;
    }
}

