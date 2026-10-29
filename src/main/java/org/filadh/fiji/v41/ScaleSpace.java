package org.filadh.fiji.v41;

import ij.ImagePlus;
import ij.measure.Calibration;
import ij.process.*;
import org.filadh.fiji.domain.PipelineSettings;
import org.filadh.fiji.results.PhysicalCalibration;

/** Raw planes are never intensity-normalized or resampled for measurements. */
public final class ScaleSpace {
    public final ImagePlus raw, model;
    public final PipelineSettings modelSettings;
    public final double sx, sy;
    public final boolean resized;
    public ScaleSpace(ImagePlus raw, RunConfig c) {
        this.raw = raw;
        PhysicalCalibration cal = PhysicalCalibration.require(raw,c.settings);
        sx = cal.pixelWidthMicron; sy = cal.pixelHeightMicron;
        int w = raw.getWidth(), h = raw.getHeight();
        int mw = c.rescale && sx < c.targetPixel * .98 ? Math.max(1,(int)Math.round(w*sx/c.targetPixel)) : w;
        int mh = c.rescale && sy < c.targetPixel * .98 ? Math.max(1,(int)Math.round(h*sy/c.targetPixel)) : h;
        resized = mw != w || mh != h;
        ImageProcessor ip = raw.getProcessor().duplicate();
        if (resized) {
            // ImageJ area averaging on shrinking axes prevents high-frequency aliasing.
            ip.setInterpolationMethod(ImageProcessor.BILINEAR);
            ip = ip.resize(mw,mh,true);
        }
        model = new ImagePlus(raw.getTitle()+"_model",ip);
        Calibration mc = raw.getCalibration().copy();
        mc.setUnit("micron"); mc.pixelWidth = w*sx/mw; mc.pixelHeight = h*sy/mh;
        model.setCalibration(mc);
        modelSettings = c.settings.copy();
        modelSettings.useManualPixelSize = false;
        modelSettings.showResults = false; modelSettings.showIntermediate = false;
    }
    public int[] labels(ImagePlus labels) {
        ImageProcessor ip = labels.getProcessor().duplicate();
        ip.setInterpolationMethod(ImageProcessor.NONE);
        if (resized) ip = ip.resize(raw.getWidth(),raw.getHeight());
        int[] out = new int[raw.getWidth()*raw.getHeight()];
        for (int i=0;i<out.length;i++) {
            out[i] = (int)ip.getf(i);
            if (out[i] < 0 || out[i] > 65535) throw new IllegalStateException("Label ID exceeds 16-bit TIFF capacity.");
        }
        return out;
    }
    public float[] probability(ImagePlus p) {
        ImageProcessor ip = p.getProcessor().duplicate();
        ip.setInterpolationMethod(ImageProcessor.BILINEAR);
        if (resized) ip=ip.resize(raw.getWidth(),raw.getHeight());
        return (float[])ip.convertToFloatProcessor().getPixels();
    }
}
