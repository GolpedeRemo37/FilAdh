# Pixel size, calibration and model sampling

FilAdh uses two pixel scales for different purposes: the acquisition scale describes the image and physical measurements; the model scale controls the pixels presented to the neural network. Both are recorded with the results.

## Check the acquisition calibration

FilAdh reads X/Y pixel size from Fiji's image calibration or supported microscopy metadata. Verify that the values are in micrometres per pixel and are appropriate for the image. If metadata are missing or wrong, set **Pixel width** and **Pixel height** for this input and position in **Analysis settings…**. The override is scoped to that image and position; it does not alter other files or rewrite the raw image metadata.

Anisotropic pixels are supported: width and height are handled separately. Do not enter an objective magnification in place of pixel size. If the acquisition has no trustworthy calibration, establish it from the acquisition settings or a calibration standard before interpreting measurements in physical units.

## When the image is finer than the model scale

![Analysis settings showing the image pixel size and model sampling](../assets/current/classifier-parameters-4120.png)

The supplied models were trained at approximately **0.108 µm/pixel**. By default, **Downscale finer images to training sampling** is enabled. When an input axis is appreciably finer than the target, FilAdh resamples that axis toward the chosen target (default 0.108 µm/pixel) before inference. The two axes are handled independently, so non-square pixels need not be forced to one identical resize ratio.

For example, a 1600 × 1600 image at 0.054 µm/pixel covers about 86.4 µm per side. At a 0.108 µm/pixel model scale, inference uses roughly 800 × 800 pixels over the same field of view. This reduces the sampling density; it does not crop the image.

After inference, discrete object labels are mapped back to the acquisition grid with nearest-neighbour interpolation. Probability maps use bilinear interpolation. Object measurements are calculated from the original image grid and its calibration. Thus the exported masks align with the original pixel coordinates, but upsampling cannot restore detail that was absent from the model-scale prediction.

The resizer only acts on an axis when its input pixel size is below 98% of the target. With the default target of 0.108 µm/pixel, that means below about 0.1058 µm/pixel. For example, at 0.054 µm/pixel, each dimension is reduced by about one half, keeping the same field of view. Width and height are tested independently. Check the Log and `run_metadata.json` for the actual input calibration and model dimensions for each processed plane.

## When the image is coarser

The plugin does not enlarge coarser images to pretend that they have finer detail. Acquisitions coarser than the training sampling can give degraded segmentation or classification. Resampling cannot recover spatial information lost during acquisition. Compare results across resolutions cautiously and validate the method on representative images from each acquisition condition.

For a controlled comparison, keep acquisition settings, channel assignments and analysis parameters consistent. Report the pixel size, whether downscaling was enabled, and the target sampling. See [reporting an analysis](reproducibility.md).
