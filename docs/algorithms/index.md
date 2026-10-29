# How it works

This section explains what FilAdh actually computes, in enough detail that you can predict
its behaviour and diagnose a surprising result.

It is written from inspection of the compiled plugin. Where something is an assertion from
the model manifest rather than something verified here, it says so.

| Page | What it covers |
|---|---|
| [Focal adhesion pipeline](focal-adhesions.md) | Enhancement → segmentation → threshold → marker watershed → area filtering. |
| [Actin filament pipeline](filaments.md) | Mask + tangent prediction → skeletonisation → junction analysis → cuts and bridges → growth → length filtering. |
| [Filament classification](classification.md) | Three-channel input → per-pixel four-class softmax → object-level averaging → argmax over foreground classes. |
| [The neural networks](models.md) | What is inside the four `.pt` files, what can be recovered from them, and what cannot. |

## The shared front end

Both segmentation pipelines start the same way.

### Normalisation

For each plane, FilAdh finds the finite minimum *m* and maximum *M* across the **entire**
image, then maps every pixel:

```text
v' = clip((v − m) · 1/(M − m + 1e-8), 0, 1)
```

- If *M* is not greater than *m*, it falls back to `m = 0, M = 1`.
- Non-finite samples (NaN, ±∞) are replaced by *m* before this.

!!! warning "A constant image does not normalise to zero"
    Because of the `m = 0, M = 1` fallback, a uniform plane of value 0.3 normalises to
    approximately 0.3, not to 0. A blank or near-constant input will therefore be fed to the
    network as a plausible-looking mid-grey rather than being rejected. Screen out
    uninformative planes during quality control — FilAdh will not do it for you.

The one exception is the **classifier's raw actin channel**, which is scaled between the
1st and 99.7th percentiles of its finite pixels and clipped to [0, 1], as in training. There
is no background subtraction, resizing, channel mixing, or tiling anywhere in these paths.
What you select is what the network sees.

### Padding

Dimensions are rounded up to a multiple of 16:

```text
padded = (n + 15) / 16 * 16      (integer division)
```

Padding is added to the **right and bottom only**, so the image origin never moves. After
inference, the top-left `H × W` region is cropped back out.

Which padding mode is used depends on the stage:

| Stage | Padding |
|---|---|
| FA enhancement and segmentation | Reflection (excluding the boundary pixel) |
| SF mask and tangent | Reflection |
| Classification (all three channels) | Edge replication |

That difference affects inference near the image border. It is a real asymmetry in the
implementation, not a documentation simplification.

### Thresholding

FilAdh applies a numerically stable sigmoid to the cropped logits:

```text
z ≥ 0 :  1 / (1 + exp(−z))
z < 0 :  exp(z) / (1 + exp(z))
```

The result is cast to `float` and compared **strictly greater than** the `double` threshold.
Equality fails. At a threshold of exactly `1.0`, no finite probability can pass. (The Python
pipeline uses `≥`; a probability exactly equal to the threshold is vanishingly rare, and the
end-to-end comparisons in [validation](../about/validation.md) show no effect.)

---

## Tensor layout

A detail that matters if you compare FilAdh against a Python reimplementation.

`JdllRunner` builds tensors with ImgLib2 dimensions `[W, H, C, 1]` and permutes them to
**`bcyx`**, shape `[1, C, H_pad, W_pad]` — the NCHW layout a Python pipeline builds from
`a[y, x]`, and the layout the models were trained on. JDLL passes dimensions to PyTorch in
exactly this order. Outputs are read back as `[1, C, H, W]` and swapped to row-major pixels.

On the test images, plugin probability maps match the same TorchScript models run in Python
to at most 1.7·10⁻⁴ (mask Dice 1.000).

!!! info "Changed in 4.0"
    Earlier builds declared `bcxy` with shape `[1, C, W, H]`, so the networks received the
    transposed image and their output was transposed back. The result looked correctly
    placed but differed from the published models (FA Dice ≈ 0.88, SF ≈ 0.80 against the
    correct orientation). Results from those builds are not reproducible with 4.0.

## A note on `maxLabel`

The log reports object counts as `maxLabel`, the highest label value in use. In 4.0 the
objects that survive the final filters are numbered without gaps, so `maxLabel` equals the
number of objects, the CSV row count and the number of unique IDs in the label image.
