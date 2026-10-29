# Measurement reference

There are **34 selectable fields**: 26 in each segmentation schema (FA and SF), 18 in the
classification schema, with 10 shared between them.

CSV column order follows the family schema, **not** the order you ticked boxes in.

Notation is defined in the [reference conventions](index.md#conventions-used-in-this-section).

## The shape formulas

For an object's pixel set Ω with `N = |Ω|` pixels, using calibrated coordinates
`X = (x+0.5)·sx` and `Y = (y+0.5)·sy`:

```text
a = mean(X²) − mean(X)²        (clamped ≥ 0)
b = mean(Y²) − mean(Y)²        (clamped ≥ 0)
c = mean(XY) − mean(X)·mean(Y)

φ    = ½ · atan2(2c, a − b),  wrapped to [0, π)
λmax = ((a + b) + sqrt((a − b)² + 4c²)) / 2,  clamped ≥ 0
```

| Quantity | Formula |
|---|---|
| **FA length** | `4 · sqrt(λmax)` — second-moment major axis |
| **SF length** | `max(q) − min(q) + |sx·cos φ| + |sy·sin φ|`, where `q = X·cos φ + Y·sin φ` |

The SF form projects pixel centres onto the major axis and then adds the pixel's own support
along that axis, so a single pixel has non-zero length. A single-pixel FA has length exactly
zero.

## Classification probabilities

```text
p_c = softmax over 4 logits, with +1e-12 in the denominator
P_c = mean over Ω of p_c,   for c ∈ {1, 2, 3}
```

The class is `argmax(P₁, P₂, P₃)`; ties favour the lower class number. Background remains in
the denominator but is excluded from the choice, so **the three reported probabilities need
not sum to 1**.

---

Classification results arrive as their own table:

![The Actin Filament Classification results table](../assets/current/classifier-review-4120.png)

## All 34 fields

### Identity

| Field | Family | Meaning | Type |
|---|---|---|---|
| `Object_Type` | FA, SF | Literal `FA` or `SF` | text |
| `Object_ID` | FA, SF | Positive label `k`; stable within a review session | integer |
| `Filament_ID` | Class | The SF label `k` this row describes | integer |

### Classification

| Field | Meaning | Unit |
|---|---|---|
| `Class_ID` | `1` Dorsal, `2` Ventral, `3` Peripheral. Editable by manual correction. | integer |
| `Class_Label` | Name for `Class_ID` | text |
| `Class_Color` | Display colour name | text |
| `Probability_Dorsal` | `P₁` | dimensionless, `[0,1]` |
| `Probability_Ventral` | `P₂` | dimensionless, `[0,1]` |
| `Probability_Peripheral` | `P₃` | dimensionless, `[0,1]` |
| `Winning_class_confidence` | `P` of the selected class. **After manual correction this may not equal `max(P₁,P₂,P₃)`.** | dimensionless |

### Geometry

| Field | Family | Definition | Unit |
|---|---|---|---|
| `Area_px` | All | `N` | pixel count |
| `Area_calibrated` | All | `N · sx · sy` | µm² |
| `Area_unit` | All | Normally `micron^2` | text |
| `Centroid_X_px` | FA, SF | `mean(x) = mean(X)/sx − 0.5` | px |
| `Centroid_Y_px` | FA, SF | `mean(y) = mean(Y)/sy − 0.5` | px |
| `Centroid_X_calibrated` | FA, SF | `mean((x+0.5)·sx)` | µm |
| `Centroid_Y_calibrated` | FA, SF | `mean((y+0.5)·sy)` | µm |
| `Length_calibrated` | FA, SF | FA: `4·sqrt(λmax)`; SF: projected extent along φ including pixel support | µm |
| `Length_px` | FA, SF | `Length_calibrated / sqrt(sx·sy)` — an **equivalent** pixel count, not a direct count | equivalent px |
| `Length_unit` | FA, SF | Normally `micron` | text |
| `Orientation_deg` | FA, SF | `180φ/π`. Horizontal = 0°, vertical = 90°, range `[0, 180)` | degrees |
| `Length_method` | FA, SF | FA: `second-moment major axis`; SF: `calibrated major-axis projected extent` | text |

### Intensity

All computed on the **raw source plane**, not the normalised or enhanced image.

| Field | Family | Definition | Unit |
|---|---|---|---|
| `Mean_raw_intensity` | FA, SF | `Σ I / N` | source units |
| `Min_raw_intensity` | FA, SF | `min I over Ω` | source units |
| `Max_raw_intensity` | FA, SF | `max I over Ω` | source units |
| `Integrated_raw_intensity` | FA, SF | `Σ I` — **not** multiplied by physical area | sum of source values |
| `Mean_model_probability` | FA, SF | `Σ p / N` from that family's segmentation sigmoid map | dimensionless |

### Parameter provenance

Repeated on every row of every family, so an orphaned CSV still describes its run.

| Field | Definition |
|---|---|
| `FA_probability_threshold` | The run's `faThreshold` |
| `FA_minimum_area_micron2` | The run's FA physical area cutoff |
| `FA_minimum_area_resolved_px` | `max(1, ceil(A_min / (sx·sy)))` for **this row's** measurement source |
| `FA_marker_distance_px` | The watershed marker spacing **resolved to pixels** for this row's calibration: `max(1, round(0.432 / sqrt(sx·sy)))` |
| `SF_probability_threshold` | The run's `sfThreshold` |
| `SF_minimum_skeleton_length_micron` | The run's physical SF minimum |
| `SF_minimum_skeleton_length_resolved_px` | `max(1, ceil(L_min / sqrt(sx·sy)))` for this row's measurement source |

!!! note "`FA_marker_distance_px` is a resolved value, not a setting"
    The setting you edit is `faMarkerDistanceMicron`, in micrometres. This column is what it
    became in pixels for this particular image. At `0.10833 µm/px` and the default
    `0.432 µm`, it reads **4** (earlier builds floored it to 3).

!!! warning "Parameter columns can differ between families"
    Common parameter columns are populated even when the other pipeline did not run. In a
    classification table, `FA_minimum_area_resolved_px` is recomputed with the **actin**
    channel's calibration — which can differ from the FA channel's if the two have different
    scales. FilAdh does not enforce matched calibration between the two panels.<br>
    Drop duplicated parameter columns from one side before joining tables.

---

## Family availability

| | FA | SF | Classification |
|---|:---:|:---:|:---:|
| Identity (`Object_Type`, `Object_ID`) | ✅ | ✅ | — |
| `Filament_ID` | — | — | ✅ |
| Class fields and probabilities | — | — | ✅ |
| Area fields | ✅ | ✅ | ✅ |
| Centroid, length, orientation | ✅ | ✅ | — |
| Raw intensity, model probability | ✅ | ✅ | — |
| Parameter provenance | ✅ | ✅ | ✅ |

Classification tables do **not** carry centroid, orientation, length, or intensity. Join
`Filament_ID` to the SF table's `Object_ID` **within the same plane** to get them.

---

## Meanings of filament length

The word "length" refers to two different quantities in two different places.

### 1 · The inclusion filter (skeleton count)

**Where:** inside the V3 postprocessor; determines which filaments exist.

Re-skeletonise each candidate label and **count skeleton pixels**. Keep labels with at
least `ceil(L_min / sqrt(sx·sy))` pixels (14 px at the default 1.5 µm and 0.108 µm/px).

A diagonal step counts as one pixel, so this is not Euclidean arc length — it
systematically underestimates a diagonal path by up to √2.

### 2 · The CSV `Length_calibrated`

**Where:** the measurement table; what you report.

Projects along the **covariance major axis φ**:

```text
Length = max(q) − min(q) + |sx·cos φ| + |sy·sin φ|
where  q = X·cos φ + Y·sin φ
```

!!! danger "The consequence"
    A filament is **included** by its skeleton count and **reported** by its projected
    extent. For a straight fibre these nearly coincide. For a curved one the projected
    extent is shorter, and both differ from the arc length a biologist means by "filament
    length".<br>
    The `Length_method` column says `calibrated major-axis projected extent`, which is
    accurate. State this explicitly in your methods.

!!! info "Changed in 4.0"
    Earlier builds applied a third definition as a second inclusion filter (extent along
    the mean model tangent). It is not part of the published pipeline and was removed.

Current metadata records the projected-extent length method. Segmentation probabilities of supplied classifier masks are unavailable.

---

## Worked examples

Useful for verifying a reimplementation.

**Area cutoff.** Ten pixels at `0.1 × 0.1 µm/px` have area `0.1 µm²`. A `0.1 µm²` cutoff
resolves to exactly 10 pixels. Reproduce the floating-point `ceil` directly rather than
rounding by hand — borderline cases depend on it.

**A five-pixel horizontal filament**, `x = 0…4`, at `sx = 0.2`, `sy = 0.1`:

| Quantity | Value |
|---|---|
| SF projected length | `1.0 µm` |
| Calibrated X centroid | `0.5 µm` |
| X centroid in pixels | `2.0` |
| FA second-moment length for the same pixels | `4·sqrt(0.08) = 1.13137 µm` |

**Single pixel.** An FA has length exactly `0`. An SF has non-zero length, because of the
pixel-support term.

---

## Edge cases that will bite you

!!! danger "NaN and Infinity reach the intensity measurements"
    Non-finite raw values are sanitised for **model preprocessing** — but they are **not**
    filtered out of the intensity accumulators.<br>
    A single NaN pixel inside an object contaminates that object's
    `Mean_raw_intensity`, `Integrated_raw_intensity`, `Min_raw_intensity`, and
    `Max_raw_intensity`.<br>
    Screen your raw images for non-finite values before analysis, and treat any non-finite
    CSV entry as missing data, not as a number.

**ROI polygons vs label pixels.** Measurements are computed from **label pixels**. The ROI
ZIP contains ImageJ `Wand`-traced polygons. For objects with holes or disconnected parts,
these are not identical. Re-measuring the exported ROIs elsewhere can give slightly
different values — both are correct for what they measure.

**IDs are not contiguous.** The final physical filters leave gaps, and manual deletion
creates more. Never assume `max(ID) == object count` — use row counts.

**`Mean_model_probability` is not calibrated confidence.** It is the mean sigmoid output over
the object. It reflects how confidently the network fired, not how likely the object is to
be biologically real.

**Manual curation changes the population.** Deleting rows changes what your statistics are
computed over. Keep the raw export and record what was removed.
