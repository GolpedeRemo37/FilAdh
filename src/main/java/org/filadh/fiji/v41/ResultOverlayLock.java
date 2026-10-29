package org.filadh.fiji.v41;

import ij.*;
import ij.gui.*;

/** ImageJ TIFF stores ROIs, but does not retain Overlay's selectable/draggable flags. */
public final class ResultOverlayLock implements ImageListener {
    private static boolean installed;
    private boolean updating;
    public static synchronized void install() {
        if(installed)return;
        ImagePlus.addImageListener(new ResultOverlayLock());installed=true;
    }
    public void imageOpened(ImagePlus image){lock(image);}
    public void imageUpdated(ImagePlus image){lock(image);}
    public void imageClosed(ImagePlus image){}
    private void lock(ImagePlus image) {
        if(updating || image==null || !"true".equals(image.getProp("FilAdh.LockOverlay")))return;
        updating=true;
        try {
            Overlay overlay=image.getOverlay();
            if(overlay!=null && (overlay.isSelectable() || overlay.isDraggable())) {
                overlay.selectable(false);overlay.setDraggable(false);image.setOverlay(overlay);
            }
            Roi selected=image.getRoi();
            if(selected!=null && selected.getProperty("FilAdh.ID")!=null)image.deleteRoi();
        } finally {updating=false;}
    }
}
