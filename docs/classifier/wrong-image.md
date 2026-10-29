# Check an input problem

| What you see | What to check |
|---|---|
| Run is disabled | Confirm that all three viewers have an image and a selected channel. Read the progress message and Log for a pairing, channel or range issue. |
| Missing partners in a collection | Check that sample names share a common identity. Add role endings in Analysis settings for conventions the automatic matcher does not recognise. |
| A black or empty mask preview | Confirm that the selected file is a segmentation, and inspect C/Z/T. Black may also mean that the mask contains no foreground on that plane. |
| Mask looks like an intensity image | Choose an instance-label TIFF or binary mask. A greyscale intensity image does not define filament object IDs. |
| Error says X/Y differs | The masks must already align with the actin image in width and height. The plugin does not register them. |
| Error identifies Z or T | Either provide matching multidimensional masks, or select just one corresponding Z or time point when a mask contains a single plane on that axis. |
| Pixel calibration differs | Check the metadata or set the pixel width and height for the specific source and position. Confirm the masks correspond to that image. |
| Downscaling removes labelled objects | Disable downscaling in Analysis settings to preserve all supplied IDs. A classifier cannot assign a class to an object absent from its resized input. |
| A selected plane is not segmented | Read the missing-segmentation warning. Cancel to choose saved planes, or Continue to record an explicitly black, unclassified plane. |

## Confirm sample correspondence

Names help match a collection; they do not demonstrate that images are aligned. Compare recognizable structures across the three previews before processing. Binary masks merge touching foreground into one object, so instance labels are preferable when object identity matters at contacts or crossings.

For one file in each viewer, the selected triplet can be used even when filenames differ. For collections, files must match uniquely by saved FilAdh identity or recognized names and role endings. When the sample naming is ambiguous, split the inputs or add explicit filename endings rather than relying on file order.
