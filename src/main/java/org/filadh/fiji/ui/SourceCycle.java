package org.filadh.fiji.ui;

import ij.ImagePlus;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class SourceCycle {
    private static final Pattern RESULT = Pattern.compile(".*_C[0-9]+_Z[0-9]+_T[0-9]+_(FA|SF)_[A-Za-z_]+$");

    private SourceCycle() {
    }

    public static List<ImagePlus[]> inputsOnly(List<ImagePlus[]> list) {
        ArrayList<ImagePlus[]> arrayList = new ArrayList<ImagePlus[]>();
        for (ImagePlus[] imagePlusArray : list) {
            boolean bl = imagePlusArray.length > 0;
            for (ImagePlus imagePlus : imagePlusArray) {
                if (imagePlus != null && (imagePlus.getProperty("FilAdh.ResultType")!=null || (imagePlus.getTitle() != null && RESULT.matcher(imagePlus.getTitle()).matches()))) continue;
                bl = false;
            }
            if (bl) continue;
            arrayList.add(imagePlusArray);
        }
        return arrayList;
    }

    public static int index(List<ImagePlus[]> list, ImagePlus imagePlus, int n) {
        int n2 = list.size();
        for (int i = 0; i < n2; ++i) {
            for (ImagePlus imagePlus2 : list.get(i)) {
                if (imagePlus2 != imagePlus) continue;
                return Math.floorMod(i + n, n2);
            }
        }
        return n > 0 ? 0 : n2 - 1;
    }
}

