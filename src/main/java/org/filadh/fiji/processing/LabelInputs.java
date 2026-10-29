package org.filadh.fiji.processing;

import ij.ImagePlus;
import ij.process.ByteProcessor;
import ij.process.ImageProcessor;
import java.awt.image.ColorModel;
import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.Locale;
import org.filadh.fiji.processing.ImageOps;

public final class LabelInputs {
    public static final int MAX_LABEL = 65535;
    public static final double MIN_LABEL_COHERENCE = 0.5;

    private LabelInputs() {
    }

    public static Prepared read(ImageProcessor imageProcessor, String string) {
        if (imageProcessor == null) {
            throw new IllegalArgumentException(string + ": the image has no pixel data.");
        }
        if (imageProcessor.getNChannels() > 1) {
            throw new IllegalArgumentException(string + ": RGB images are not supported. Use an 8-, 16- or 32-bit label image or mask.");
        }
        int n = imageProcessor.getWidth();
        int n2 = imageProcessor.getHeight();
        int[] nArray = new int[n * n2];
        BitSet bitSet = new BitSet();
        int n3 = 0;
        for (int i = 0; i < n2; ++i) {
            for (int j = 0; j < n; ++j) {
                int n4;
                float f = imageProcessor.getf(j, i);
                if (!Float.isFinite(f) || f < 0.0f || (double)f != Math.rint(f)) {
                    throw new IllegalArgumentException(string + " contains values that are not whole numbers (e.g. " + f + " at x=" + j + ", y=" + i + "). Use a label image or a binary mask, not an intensity or probability image.");
                }
                if (f > 65535.0f) {
                    throw new IllegalArgumentException(string + " contains the ID " + (long)f + "; FilAdh supports IDs up to 65535.");
                }
                nArray[i * n + j] = n4 = (int)f;
                if (n4 <= 0) continue;
                bitSet.set(n4);
                ++n3;
            }
        }
        double d = nArray.length == 0 ? 0.0 : (double)n3 / (double)nArray.length;
        int n5 = bitSet.cardinality();
        if (n5 == 1) {
            int[] nArray2 = LabelInputs.connectedComponents(nArray, n, n2);
            return new Prepared(nArray2, n, n2, true, ImageOps.maxLabel(nArray2), d);
        }
        double d2 = LabelInputs.coherence(nArray, n, n2);
        if (d2 < 0.5) {
            throw new IllegalArgumentException(String.format(Locale.ROOT, "%s does not look like a label image or a mask: it has %d different values, and only %.0f %% of neighbouring object pixels share a value (label images: usually above 90 %%). This is typical of an intensity image. Classifying it would turn every grey level into a separate filament and give noise. Choose the label image or binary mask instead.", string, n5, 100.0 * d2));
        }
        return new Prepared(nArray, n, n2, false, n5, d);
    }

    public static double coherence(int[] nArray, int n, int n2) {
        long l = 0L;
        long l2 = 0L;
        for (int i = 0; i < n2; ++i) {
            int n3 = i * n;
            for (int j = 0; j < n; ++j) {
                int n4 = nArray[n3 + j];
                if (n4 == 0) continue;
                if (j + 1 < n && nArray[n3 + j + 1] != 0) {
                    ++l;
                    if (nArray[n3 + j + 1] == n4) {
                        ++l2;
                    }
                }
                if (i + 1 >= n2 || nArray[n3 + n + j] == 0) continue;
                ++l;
                if (nArray[n3 + n + j] != n4) continue;
                ++l2;
            }
        }
        return l == 0L ? 1.0 : (double)l2 / (double)l;
    }

    public static double coherence(ImageProcessor imageProcessor) {
        int n = imageProcessor.getWidth();
        int n2 = imageProcessor.getHeight();
        int[] nArray = new int[n * n2];
        for (int i = 0; i < nArray.length; ++i) {
            float f = imageProcessor.getf(i);
            if (!Float.isFinite(f) || f < 0.0f || (double)f != Math.rint(f)) {
                return 0.0;
            }
            nArray[i] = (int)Math.min(2.1474836E9f, f);
        }
        return LabelInputs.coherence(nArray, n, n2);
    }

    static int[] connectedComponents(int[] nArray, int n, int n2) {
        int[] nArray2 = new int[nArray.length];
        ArrayDeque<Integer> arrayDeque = new ArrayDeque<Integer>();
        int n3 = 0;
        for (int i = 0; i < nArray.length; ++i) {
            if (nArray[i] == 0 || nArray2[i] != 0) continue;
            if (n3 == 65535) {
                throw new IllegalArgumentException("The mask contains more than 65535 separate objects.");
            }
            nArray2[i] = ++n3;
            arrayDeque.add(i);
            while (!arrayDeque.isEmpty()) {
                int n4 = (Integer)arrayDeque.removeFirst();
                int n5 = n4 % n;
                int n6 = n4 / n;
                for (int j = -1; j <= 1; ++j) {
                    for (int k = -1; k <= 1; ++k) {
                        int n7;
                        int n8 = n5 + k;
                        int n9 = n6 + j;
                        if (k == 0 && j == 0 || n8 < 0 || n9 < 0 || n8 >= n || n9 >= n2 || nArray[n7 = n9 * n + n8] == 0 || nArray2[n7] != 0) continue;
                        nArray2[n7] = n3;
                        arrayDeque.add(n7);
                    }
                }
            }
        }
        return nArray2;
    }

    public static ImageProcessor plane(ImagePlus imagePlus, int n, int n2, int n3, int n4, int n5) {
        int n6 = Math.max(1, Math.min(imagePlus.getNChannels(), n));
        if (imagePlus.getNSlices() == n4 && imagePlus.getNFrames() == n5) {
            return imagePlus.getStack().getProcessor(imagePlus.getStackIndex(n6, n2, n3));
        }
        if (imagePlus.getNChannels() == 1 && imagePlus.getStackSize() == n4 * n5) {
            return imagePlus.getStack().getProcessor((n3 - 1) * n4 + n2);
        }
        return null;
    }

    public static final class Prepared {
        public final int[] labels;
        public final int width;
        public final int height;
        public final boolean fromMask;
        public final int objects;
        public final double foregroundFraction;

        private Prepared(int[] nArray, int n, int n2, boolean bl, int n3, double d) {
            this.labels = nArray;
            this.width = n;
            this.height = n2;
            this.fromMask = bl;
            this.objects = n3;
            this.foregroundFraction = d;
        }

        public String kind() {
            return this.fromMask ? "binary mask, labelled as 8-connected components" : "label image";
        }

        public ImagePlus labelImage(String string) {
            ImagePlus imagePlus = ImageOps.labelImage(string, this.labels, this.width, this.height);
            imagePlus.setTitle(string);
            return imagePlus;
        }

        public ImagePlus maskImage(String string) {
            byte[] byArray = new byte[this.labels.length];
            for (int i = 0; i < this.labels.length; ++i) {
                byArray[i] = (byte)(this.labels[i] > 0 ? -1 : 0);
            }
            return new ImagePlus(string, (ImageProcessor)new ByteProcessor(this.width, this.height, byArray, (ColorModel)null));
        }
    }
}

