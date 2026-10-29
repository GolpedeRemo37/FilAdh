# The neural networks

FilAdh ships four TorchScript archives in `models/FilAdhExact/`. This page records what
they are, where they come from, and how they were checked.

## The four models

| File | Size | In → Out | Role | Source checkpoint |
|---|---:|---|---|---|
| `fa_enhancement_jdll.pt` | 30.5 MB | `B×1×H×W` → `B×1×H×W` | NAFNet-GAN generator; enhances the adhesion channel | `Step_1_FA_Enhancement_Best_Poisson50_TransferLearned.pth` (epoch 26) |
| `fa_segmentation_jdll.pt` | 10.1 MB | `B×2×H×W` → `B×1×H×W` | Graph-bottleneck attention U-Net; adhesion foreground **logits** from raw + enhanced | `FA_Graph_raw_enhanced_failures_Poisson50_TransferLearned_best.pth`, *StableLR* run (epoch 56) |
| `sf_mask_tangent_jdll.pt` | 9.8 MB | `B×1×H×W` → `B×3×H×W` | Filament mask logit plus undirected tangent (cos 2θ, sin 2θ) | `actin_tangent_degraded_best.pth` (epoch 42) |
| `filament_classifier_jdll.pt` | 9.8 MB | `B×3×H×W` → `B×4×H×W` | Background/dorsal/ventral/peripheral logits from SF mask, FA mask and raw actin | `filament_classifier_best.pth` (epoch 178) |

The focal-adhesion pair and the filament model are the **degradation-aware** checkpoints:
they were initialised from the clean models and trained further with degradations sampled
50 % Poisson–Gaussian noise and 1/6 each of PSF blur, Gaussian defocus and clean images.

!!! note "Clean focal-adhesion models"
    The clean FA pair shipped with 3.5.2 (`Step_1_FA_Enhancement_Best_All_3_Datasets_V2`,
    `Step_2_FA_Segmentation_Best_All_3_Datasets_V2`) is part of the
    companion study's code release. It is an alternative for consistently
    high-quality acquisitions. To use it, export it to
    TorchScript in the same way, copy the two files over the ones in `models/FilAdhExact/` and restart Fiji.

## Hashes

| Model | SHA-256 | Bytes |
|---|---|---:|
| `fa_enhancement_jdll.pt` | `e5d21dd37b09702395e8aab62dead656c8bf36ca62112f81db2a9ec98cefd20b` | 30,485,338 |
| `fa_segmentation_jdll.pt` | `c71222910385a4add9d74b531e7cba22056885dd2cafc312cd920a69bfa22007` | 10,110,519 |
| `sf_mask_tangent_jdll.pt` | `bce87060cf57898de04b2ec0a751970fd93278a83f5f4efd0bfed60cf9f6568a` | 9,797,388 |
| `filament_classifier_jdll.pt` | `b9899c230fe7d3f616760d9aea582b5d9fe1890bf40db15f177fa476f4f652e6` | 9,768,292 |

These match `MODEL_MANIFEST.json` and `models/FilAdhExact/SHA256SUMS.txt`.

!!! info "Checked at the start of every run"
    Before any analysis, FilAdh computes the SHA-256 of the four model files and stops with
    *Model SHA-256 mismatch* if one differs from the value compiled into the plugin. The
    verified hashes are written to `run_metadata.json`. Checking the files yourself with
    `VERIFY_FILADH` is still useful before a run whose provenance matters.

## Export

- TorchScript archives (versions 3–4) with standard ATen operators, compatible with the
  bundled LibTorch 2.0 JDLL engine.
- The deformable convolution in the FA segmenter (`torchvision::deform_conv2d`, which
  LibTorch 2.0 cannot run) is replaced by an equivalent bilinear `grid_sample` + `conv2d`
  formulation. Against torchvision it differs by at most 1.3·10⁻⁵.
- Each exported FA model matches its PyTorch checkpoint to ≤ 1·10⁻⁵ at 64×80, 80×96 and
  528×704 inputs.

## Tensor layout

FilAdh passes images to the networks as **`bcyx`**, shape `[1, C, H, W]` (NCHW), which is
the layout the models were trained on. Outputs are read back in the same layout.

!!! info "Fixed in 4.0"
    Up to 3.5.2 the tensors were declared `bcxy` with shape `[1, C, W, H]`. JDLL passes
    dimensions to PyTorch in the declared order, so the networks received the image
    transposed. The output was transposed back, which made the masks look correctly placed
    while the networks were in fact working on a mirrored image. Probability maps from
    4.0 match the same models run in Python to 1.7·10⁻⁴ (mask Dice 1.000); see
    [validation](../about/validation.md).

## Input normalisation

| Network | Normalisation | Padding |
|---|---|---|
| FA enhancement, FA segmentation, SF | min–max to [0, 1] over the plane | reflect, to a multiple of 16 |
| Classifier (raw actin channel) | 1st–99.7th percentile, clipped to [0, 1] | edge replicate, to a multiple of 16 |

The enhancer output is clipped to [0, 1] and passed with the normalised raw image to the
segmenter.

## Internal operations worth knowing about

The classifier contains internal softmax operations and sigmoid attention gates for spatial
and graph aggregation. These are not the final pixel-class softmax, which is applied in Java
after inference. Internal permutations (for example `[0, 2, 1]` in the graph assignment) act
on feature tensors, not image axes.

## Model caching

`JdllRunner` caches loaded models by **absolute path** for the lifetime of the session, and
closes them when the FilAdh window closes.

!!! warning
    The hash is read from disk at each run, but the loaded network stays cached for the
    session. Restart Fiji after changing any model file.

## Replacing a model

Replacing a model is a change to the plugin, not a file swap. The expected hashes are compiled
into the plugin, so a replaced file is refused at the start of a run.

1. Keep the exact filenames; lookup is by name.
2. Match the tensor contracts in the table above. A model with the same shapes but
   different semantics fails *silently*, and the hash check cannot detect it.
3. Update the expected hashes in the plugin source and rebuild the JAR (see the
   development archive; it is not part of this runtime package).
4. Update `MODEL_MANIFEST.json` and `SHA256SUMS.txt`.
5. Revalidate downstream results.
