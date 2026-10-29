package org.filadh.fiji.io;

import ij.ImagePlus;

public final class OutputNames {
    private OutputNames() {
    }

    public static ImagePlus withSeries(ImagePlus imagePlus, int n, ImagePlus[] imagePlusArray) {
        if (imagePlus == null || imagePlusArray == null || imagePlusArray.length <= 1) {
            return imagePlus;
        }
        String string = imagePlus.getTitle();
        ImagePlus imagePlus2 = n >= 1 && n <= imagePlusArray.length ? imagePlusArray[n - 1] : null;
        String string2 = imagePlus2 == null ? null : imagePlus2.getTitle() + "_C";
        String string3 = "_S" + n;
        if (string2 != null && string.startsWith(string2)) {
            imagePlus.setTitle(imagePlus2.getTitle() + string3 + string.substring(imagePlus2.getTitle().length()));
        } else {
            imagePlus.setTitle(string + string3);
        }
        return imagePlus;
    }
}

