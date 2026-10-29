# Updated-Fiji compatibility checks — 29 October 2026

The new workflow tests FilAdh in a fresh, normally updated Fiji rather than relying on a successful source compilation. It has separate `candidate` and `published` modes, starts manually or on Mondays at 04:23 UTC, and can be called as a release-preflight job. No GitHub upload, public release, external message or scheduled Codex automation was created.

## Added files

* `.github/workflows/fiji-compatibility.yml`: Windows x86-64 CPU / Java 21 jobs, weekly schedule, manual mode selection, reusable workflow, read-only permissions, job summaries and 14-day diagnostic artifacts.
* `distribution/ci/Test-FijiCompatibility.ps1`: the same runner for local and GitHub execution; new Fiji extraction, official archive checksum, standard updates, candidate/public installation, installed-library compilation, isolated native cache and unconditional JSON result reporting.
* `distribution/src/main/java/org/filadh/distribution/FijiCompatibility.java`: maintainer-only read-only site checks, official-Updater installation, asset downloads with content checksums and actual Fiji library inventory. It has no upload operation.
* `distribution/test-support/CompatibilitySmoke.java`: synthetic C/Z/T fixtures, installed menu/classpath checks, model hashes and forwards, both pipelines, repeated exports, review and pre-inference cancellation checks.
* `distribution/src/test/java/org/filadh/distribution/FijiCompatibilityTest.java`: publication completeness, permitted URL boundaries, loopback installation/download and tampered-asset rejection tests.

README and the CI, installation, validation and publishing documentation were updated. The runtime README now records the completed first-use Windows native-cache check. The source ZIP includes these changes. Main plugin Java sources, scientific parameters, weights, engine JARs and the root Maven/SciJava dependencies were not changed by this work.

## Executed local validation

| Check | Result |
| --- | --- |
| Separate maintainer Maven project | Passed: 7 tests, no failures or skips |
| Main Maven `-Pupdate-site clean verify`, invoked by candidate runner | Passed: 16 tests, 4 opt-in native/reference tests skipped |
| Candidate mode, fresh Fiji and new native cache | Passed end to end |
| Published-installation mode against the real prepared site's loopback fixture | Passed end to end; explicit warm native cache |
| Actual public FilAdh index | Correctly reported `not-published` with exit code 4; no plugin is currently published |
| YAML syntax and PowerShell parse | Passed |
| Documentation strict build and source-archive checks | Passed |

Both successful modes updated the standard Fiji site, installed through ImageJ's Updater and compiled the probe against that installation's libraries. The tested plugin loaded from its installed JAR, not `target/classes` or Maven's application dependencies. The resulting inventories record Java, OS, library filenames, manifest versions, SHA-256 values and local Updater-index hash. Native DLL names and hashes are recorded separately.

The probe verified all four installed model hashes before inference, finite forward outputs in every channel, a native segmentation/classification run and two standalone classification runs. The standalone cases retained two explicit synthetic filament IDs and their C/Z/T output grid. Both modes also checked repeated TIFF/CSV/ROI saving, source-pixel preservation, review creation, class changes, Undo/Redo and closing reviews. Stop was requested **before inference** to check cancellation status and lock release; this is not a claim of testing mid-inference cancellation in the new smoke probe. No surviving child worker was found at completion.

Cold-cache initialization downloaded and used DJL 0.22.1 / LibTorch **1.13.1 CPU** in the new isolated directory. It did not reuse the earlier manually provisioned native cache. The existing engine directory still has its original `2.0.0` identifier; native cache provenance is recorded from actual files rather than inferred from that name.

The archive reused locally was the official `fiji-latest-portable-nojava.zip`, SHA-256 `b8259c97912e7533db1640c9aa9c819795dd6a1c3cb70838b878b4db8a6cd14a`, extracted anew for each mode and updated from the standard Fiji site. GitHub's default path downloads the archive and its current official checksum afresh. Local reuse validates extraction and updates but is not a test of transferring the full archive from GitHub's hosted runner.

Candidate assets came from the existing local runtime payload because the public site is not populated. The published installer was exercised with the actual 38-record prepared site served read-only on loopback; it selected the 17 Windows records. Its public HTTPS check was also executed and failed with the explicit absence status. Loopback success does not establish remote publication, uploader credentials or post-publication downloads.

Diagnostics are retained in `validation/fiji-compatibility-20261029/`, without weights, runtime JARs, native DLLs or private microscopy data. Complete local output bundles remain in the workspace compatibility-test directories. The input images and instance masks were generated by the probe; this did not repeat the scientific benchmark.

## Runtime artifact identity

The plugin and source JARs are unchanged from the corrected 28 October build:

* `FilAdh_Fiji.jar`: `d2c56bb3febb44e1741984180ffb6bf36dac0cc0276f8d10f356f4315195bfc7`.
* `FilAdh_Fiji-sources.jar`: `15f7284d4037c845a34c417c7d38b84393253548cad0bf0960872d8bba4b0b4c`.

The distribution tools are a separate Maven project; they are not added to the plugin JAR or installed into Fiji's application classpath.

## Activation and remaining checks

The project is currently a local source folder, not a connected Git repository. No remote GitHub Actions run was started. To activate the schedule, put the source project, including `.github/` and `distribution/`, on the repository's default branch and enable Actions. Run **Actions → Fiji compatibility → Run workflow** for an initial check.

Populate the complete FilAdh Update Site before expecting the public jobs to pass. Until then, the local `candidate -RuntimePayload ...` preflight is available; the default public jobs deliberately fail rather than pretend an absent release is compatible. The existing graphical engine-registration preparation and publishing procedure still need completing before the first public upload.

For automated release jobs, call the reusable workflow and make packaging/upload depend on it. A GitHub check cannot prevent a separate manual upload from Fiji's graphical Updater; the maintainer must check preflight results for that procedure.

Scheduled GitHub runs are best-effort, run from the default branch and can be disabled after 60 days of public-repository inactivity. Notification preferences are managed by GitHub. See [the documented workflow](docs/developer/continuous-integration.md) and [GitHub's scheduling rules](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#schedule).

Native coverage remains Windows x86-64 CPU / Java 21. Linux, macOS, GPU, long-duration memory trends and GUI screenshot automation were not tested here. A passing smoke test establishes the exercised integration paths, not compatibility with every possible image, parameter choice or future Fiji release.
