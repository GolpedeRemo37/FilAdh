package org.filadh.fiji.processing;

import ij.ImagePlus;
import java.util.Arrays;
import org.filadh.fiji.processing.ImageOps;

public final class ClassifierNormalization {
    private ClassifierNormalization() {
    }

    public static float[] percentilePadded(ImagePlus imagePlus, int n, int n2, boolean bl) {
        float f;
        float[] fArray = ImageOps.normalizedPadded(imagePlus, n, n2, bl);
        float[] fArray2 = (float[])imagePlus.getProcessor().convertToFloatProcessor().getPixels();
        int n3 = imagePlus.getWidth();
        int n4 = imagePlus.getHeight();
        int n5 = n3 * n4;
        float f2 = Float.POSITIVE_INFINITY;
        float f3 = Float.NEGATIVE_INFINITY;
        float[] fArray3 = new float[n5];
        int n6 = 0;
        for (int i = 0; i < n5; ++i) {
            f = fArray2[i];
            if (!Float.isFinite(f)) continue;
            fArray3[n6++] = f;
            f2 = Math.min(f2, f);
            f3 = Math.max(f3, f);
        }
        if (n6 == 0) {
            return new float[fArray.length];
        }
        f = f3;
        float f4 = f2;
        if (!(f > f4)) {
            f4 = 0.0f;
            f = 1.0f;
        }
        float f5 = 1.0f / (f - f4 + 1.0E-8f);
        fArray3 = Arrays.copyOf(fArray3, n6);
        Arrays.sort(fArray3);
        double d = ClassifierNormalization.percentile(fArray3, 1.0);
        double d2 = ClassifierNormalization.percentile(fArray3, 99.7);
        if (!(d2 > d)) {
            d = f2;
            d2 = f3;
        }
        if (!(d2 > d)) {
            return new float[fArray.length];
        }
        double d3 = d2 - d;
        float[] fArray4 = new float[fArray.length];
        for (int i = 0; i < fArray.length; ++i) {
            double d4 = fArray[i] / f5 + f4;
            double d5 = (d4 - d) / d3;
            fArray4[i] = (float)Math.max(0.0, Math.min(1.0, d5));
        }
        return fArray4;
    }

    private static double percentile(float[] fArray, double d) {
        double d2 = d / 100.0 * (double)(fArray.length - 1);
        int n = (int)Math.floor(d2);
        int n2 = Math.min(n + 1, fArray.length - 1);
        double d3 = d2 - (double)n;
        return (double)fArray[n] + ((double)fArray[n2] - (double)fArray[n]) * d3;
    }
}

