# Review and correct results

Review uses ImageJ image windows, overlays, measurement windows and ROI Manager. Objects are positioned on their source channel and Z/T plane. Click a label or a table row to highlight its object in white. Adhesions on the class image provide context and do not move filaments. The actin channel of the original shows filament ROIs only. Adhesion ROIs appear on a distinct adhesion channel when one is available; when adhesions came from a separate mask, they remain in the class view and ROI outputs rather than being placed on actin.

The original image and each results view stay open while you move between Z slices and time frames. FilAdh refreshes the pixels in the existing result windows, instead of hiding one image and opening another for every plane. Measurement windows are reused too; their rows follow the selected plane without accumulating extra CSV windows.

## Correcting a filament's class

Use the selected row's class dropdown. The class image, ROI colour/name and CSV update. Original model probabilities are retained; a correction does not rerun the model.

![Class table and colour key](../assets/current/classifier-review-4120.png)

Ctrl+Z undoes a correction; Ctrl+Y or Ctrl+Shift+Z redoes it. The main controls provide the same actions with curved arrows. History belongs to that image's review session and does not survive restarting Fiji.

## Delete an object in FilAdh

For the main segmentation window's results, draw an area on the original and press Delete. Whole objects touching that area on the selected analysis channel and Z/T plane are removed. Native ROI Manager deletion also works. Undo restores an accidental deletion.

Deletion is unavailable in FilAdh Classifier. Region deletion and Delete/Backspace cannot remove supplied objects. Missing managed ROIs are restored and the native Delete control is disabled during that classifier review. Class correction and Undo/Redo remain available.

## Tables, saving and closing

The measurement windows show the active plane and keep the same window while you navigate. The class editor is one table per review session. Saved CSV files remain available in the output folder.

Corrections save CSV, TIFF and ROI ZIP outputs after a short delay. Wait for the saved status before copying the output folder. A save failure is reported in the review and Log.

Closing ROI Manager is allowed and does not delete objects. Reopen it through Review → ROI Manager in FilAdh, or through Fiji.
