# Choose parameters

Start with the defaults and inspect representative results before changing a setting. Keep the selected settings consistent within a comparison.

| Setting | Default | Controls |
|---|---:|---|
| FA probability threshold | 0.5 | Foreground in the adhesion probability map |
| FA minimum area | 0.1 µm² | Small adhesions retained after separation |
| Filament probability threshold | 0.975 | Foreground used for reconstruction |
| Filament minimum skeleton length | 1.5 µm | Candidates retained by reconstruction |

Each detection value has its own Custom switch. Enable only the value you intend to change. Uncheck Custom to restore that value's default.

Pixel overrides are separate and apply to the selected input/position. Model sampling, Z/time/position ranges, destination and review are also in Analysis settings.

Classifier Analysis settings contains matching, ranges, calibration, sampling and results. Detection thresholds are absent because supplied masks bypass segmentation.

![Classifier parameters](../assets/current/classifier-parameters-4120.png)

See [parameter reference](../reference/parameters.md) for internal settings or [calibration](calibration.md) for sampling.

With separate fluorescence inputs, the main settings contains a pixel-size section for each displayed input/position. Their calibrations must agree before pairing. Z/time/position spinners use the loaded image limits; First and Last remain ordered and Step follows the inclusive range length. If the previous image was larger, settings reports that the stored range was adjusted.


### Choose individual planes

**All** shows 1 through the loaded axis maximum. **Range** starts at 1 through that maximum; change First, Last and Step as needed. For a nonconsecutive choice, press **Choose individual slices, frames or positions…** and tick the numbers you want in each group. The window can be resized and the numbered boxes wrap to fit. All and Clear control each group, and the selected numbers appear beneath the button. Each group needs at least one selection. Z, time and position choices form a Cartesian product, and every selected index is checked against each input before processing.

![Choose frames 1, 3 and 5](../assets/current/individual-selection-419.png)
