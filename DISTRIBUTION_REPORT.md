# FilAdh 4.2.0 distribution verification

Historical packaging record: the artifact hashes below identify the initial 28 October build. The current release includes subsequent input-sharing and TIFF-export fixes; see [INPUT_EXPORT_FIX_REPORT.md](INPUT_EXPORT_FIX_REPORT.md) for current hashes and executed follow-up checks. The release paths now contain that corrected build.

28 October 2026. Windows x86-64; Maven 3.9.11; Temurin JDK 21.0.12.1+1. **No upload or publication was performed.** The public FilAdh index was empty when read. User Fiji at `C:/fiji-win64/Fiji.app` was not modified.

## Delivered artifacts

The source project remains `FilAdh-4.2.0`. Sibling directory `FilAdh-4.2.0-release` contains the plugin, source attachment, three additional application libraries, original models and platform engine folders. Sibling directory `FilAdh-4.2.0-update-site` contains the Fiji delta payload, generated local site, manifest, platform/dependency records and checksums. `FilAdh-4.2.0-source.zip` contains source/build/documentation files without weights, native engines or compiled binaries.

| Artifact | SHA-256 |
| --- | --- |
| `plugins/FilAdh_Fiji.jar` | `19288dce6425f1277b6ef7d796fce59b1123a1203f552089fe5d36dd3c210a9e` |
| `FilAdh_Fiji-sources.jar` | `2d0d2500007d1e52a27645c438ed0ff5e4467fa3fe93bd3a9404f39fc958a716` |

Both hashes were reproduced by two clean `-Pupdate-site` builds on this JDK. Classes target Java 21 (major version 65). Main source compilation does not require an older plugin binary, models, acquisition files or a Fiji installation. The runtime JAR contains FilAdh classes and plugin metadata, with no embedded Fiji/JDLL classes.

## Changes made

* `pom.xml`: fixed release ZIP/manifest timestamps and build identity; removed inherited relative manifest `Class-Path`; added opt-in `update-site` profile to collect Maven runtime inputs. SciJava 45.0.0, Java 21, JDLL 0.6.2 and existing dependency management are retained.
* `distribution/pom.xml`, `distribution/src/main/java/org/filadh/distribution/UpdateSiteTool.java`: separate maintainer-only project; builds an explicit resource/dependency/platform manifest with the official Updater API, stages the local site and validates loopback installation. Not installed as plugin code.
* `distribution/src/main/java/org/filadh/distribution/PublishUpdateSite.java`: separately invoked publication entry point, guarded by `--confirm-publish=FilAdh`, using the official ImageJ CommandLine/WebDAV uploader. No credentials in source. Not executed for publication.
* `distribution/src/test/java/org/filadh/distribution/UpdaterRoundTripTest.java`: focused install/update, non-JAR resource, platform and safety checks.
* `distribution/test-support/InstalledFijiSmoke.java`, `VerifyInstalledIndex.java`: installed-Fiji-only validation drivers, outside the main plugin sources.
* `.gitignore`, `.github/workflows/build.yml`: ignore nested build outputs and add the maintainer-tool tests to the existing CI matrix. Remote CI was not run in this task.
* `README.md`, `mkdocs.yml`, `docs/getting-started/installation.md`, `docs/developer/{build,dependencies,index,update-site}.md`, `docs/about/validation.md`: installation, runtime limits, build, dependency and publication instructions. `TEST_REPORT.md` retains the previous scientific checks and now links this report. `validation/update-site-20261028/` contains the new evidence.
* Runtime release and source ZIP refreshed; Update Site staging folder added. Eleven libraries supplied by Fiji were removed from the release's application `jars/`; original copies are retained outside the deliverables in the local work backup.
* Subsequent user-requested fix: `src/main/java/org/filadh/fiji/v41/JobFolders.java`, `BatchEngine.java` and `ClassifierEngine.java` now allocate readable `Work_YYYYMMDD` job folders using the local date. Additional jobs use `_02`, `_03`, etc. Atomic directory creation prevents overwriting existing files or concurrent jobs. `src/test/java/org/filadh/fiji/v41/JobFoldersTest.java` covers repeated jobs, padded calendar dates, concurrent allocation and invalid destinations. README, changelog and output documentation describe this behavior.

Of 59 files recorded before this task, 57 retain their SHA-256 values: only the two engine entry points changed, replacing their job-folder allocation statements with the shared helper. The original 50 other main Java sources, plugin registration, four weights and two metadata files are unchanged. There are now 53 main Java source files. No algorithm, threshold, preprocessing, measurement or model training was changed, and no full scientific benchmark was repeated. The earlier 27 October artifact remains identified by its own hash in `TEST_REPORT.md`.

## Dependency and resource layout

The application payload adds JDLL `dl-modelrunner-0.6.2.jar`, `jackson-dataformat-msgpack-0.9.5.jar` and `msgpack-core-0.9.5.jar` under `jars/`. Fiji supplies ImageJ 1.54p, ImgLib2 8.0.0, Bio-Formats 8.5.0, Commons Codec 1.19.0, Compress 1.28.0, IO 2.20.0, Lang3 3.18.0, Jackson annotations/core/databind 2.19.2, JNA/JNA-platform 5.14.0, SnakeYAML 2.5 and Gson 2.14.0. The staged `fiji-provided.txt` records exact paths. These fourteen baseline files were checked byte-for-byte against the downloaded clean Fiji archive after installation: none changed.

Maven's SciJava baseline resolves Gson 2.10.1; the tested Fiji carries 2.14.0. The payload excludes the older copy. All four installed model forwards and the example smoke run passed with Fiji's Gson. Other same-version runtime libraries matched semantic JAR checksums. The complete Maven tree, including provided transitives and tests, remains in `docs/dependencies-tree.txt` and the dependency guide.

The backend libraries stay isolated under the original `engines/<engine-name>/` paths. Each platform has seven JARs: JDLL PyTorch bridge 0.4.4; DJL API/engine 0.22.1; DJL JNI 2.0.0-0.22.1; JNA 5.13.0; Commons Compress 1.22; SLF4J 2.0.6. These older isolated libraries are not copied to Fiji's application classpath. The existing Windows native cache reports LibTorch **1.13.1 CPU**, despite the engine directory's `2.0.0` identifier.

All four `.pt` weights remain under `models/FilAdhExact/`. They and the two metadata files are explicitly registered as Updater resources and dependencies of the plugin. Resource discovery is not left to the usual JAR scan. The local index is generated and validated using ImageJ `FileObject`, official checksums and `XMLFileWriter`.

| Platform | Updater tag | Status |
| --- | --- | --- |
| Windows x86-64 | `win64` | Installed and CPU smoke-tested |
| Linux x86-64 | `linux64` | Packaged; not runtime-tested |
| Linux ARM64 | `linux-arm64` | Packaged; not runtime-tested |
| macOS Apple Silicon | `macos-arm64` | Packaged; not runtime-tested |
| macOS Intel / Windows ARM64 | None | No matching engine supplied |

There are 38 records in the complete site: 1 plugin + 3 extra Java libraries + 6 model/metadata files + 28 platform engine files. The native payload is the supplied engine distribution; it does not include a newly provisioned LibTorch cache. Windows selects 17 records. Portable Fiji includes launchers for several platforms; the installation test explicitly selected the host platform to avoid treating that archive as a multi-platform installation.

## Executed checks

| Check | Result |
| --- | --- |
| Two clean Maven `-Pupdate-site clean verify` builds on JDK 21 | Passed; runtime/source JAR hashes identical |
| Source-only ZIP extracted into another directory; both Maven projects rebuilt | Passed; no models, engines, compiled JARs or old core present; runtime/source JAR hashes match release |
| Default tests including new job-folder checks | 9 passed; 4 opt-in native/reference tests skipped, no failures |
| Maintainer Maven tests | 3 passed, no failures or skips |
| Local HTTP resource install and changed-resource update, including `.pt`; subsequent rescan | Passed |
| Four platform-selection projections | Passed in the maintainer tests; only host engine selected |
| Remote test URL/path escape rejection and explicit publishing guard | Passed in the maintainer tests |
| Official fresh Fiji install through loopback Updater site | Passed; 17 Windows files installed, other engines excluded |
| Real update to final reproducible JAR through the same local site | Passed; exactly 1 file updated, weights not re-downloaded |
| Rescan with fresh Fiji's installed Updater 2.0.3 | Passed; all 17 targets reported INSTALLED |
| Native Fiji command registration | Both FilAdh and FilAdh Classifier registered |
| Model discovery without development model/engine path overrides | Passed from installed Fiji paths |
| All four TorchScript weights | Loaded; 128 × 128 finite forward outputs with expected shapes |
| Existing example image | 128 × 128 crop from STACK.tif, T3, FA C3 / actin C2 processed; expected TIFFs, CSVs and metadata generated |
| Native worker shutdown in installed smoke | No child workers left after completion |
| Preservation snapshot | 57/59 original file checksums unchanged; only the two requested job-folder allocation sites changed |
| Documentation build | MkDocs strict build passed |

The installed smoke used a separate, hidden JVM and the installed Fiji's library classpath, including its own Gson 2.14.0. It did not use Maven-resolved runtime dependencies to mask installation problems. The initial packaging candidate passed; the final job-naming build was then updated through the site and its installed smoke repeated to check the real `Work_YYYYMMDD` output directory. Prior full scientific, lifecycle and memory tests are historical evidence in `TEST_REPORT.md`; they were not repeated or relabelled as new tests.

Fresh Fiji provenance: [official portable no-Java archive](https://downloads.imagej.net/fiji/latest/fiji-latest-portable-nojava.zip), downloaded 28 October 2026, HTTP modification date 23 October 2026, 907,907,866 bytes, SHA-256 `b8259c97912e7533db1640c9aa9c819795dd6a1c3cb70838b878b4db8a6cd14a`. The extracted application root was `Fiji/`; its own libraries and index were used. Maintainer tools compile against SciJava-managed Updater 2.0.1/WebDAV uploader 0.3.3; the separate rescan uses installed Updater 2.0.3.

## Remaining external checks

The public upload, WebDAV credentials/permissions and post-publication installation have not been tested. The packaged site is a local candidate, not a claim that FilAdh 4.2.0 is available online. The existing project/source/model/native redistribution questions in `LICENSING.md` remain for the authors; this task does not assign a license.

The Windows smoke used the existing DJL native cache. Cold-cache network bootstrap, offline provisioning, GPU execution, Linux and macOS runtime behavior remain untested. No macOS Intel or Windows ARM64 backend is included. The source JDK 25 checks in the historical report are distinct from this JDK 21 distribution check.

## Exact publication workflow

Follow [docs/developer/update-site.md](docs/developer/update-site.md) for complete commands and [the official ImageJ uploading guide](https://imagej.net/update-sites/setup#uploading-files-to-your-update-site).

1. Resolve the release terms and confirm the account can upload to `FilAdh`. Obtain explicit authorization to publish.
2. Build the maintainer project and classpath with `mvnw.cmd -f distribution/pom.xml verify dependency:build-classpath -Dmdep.outputFile=target/classpath.txt`.
3. Use a clean publisher Fiji with the standard Fiji sites. Copy only the prepared `FilAdh-4.2.0-update-site/Fiji.app/` delta contents into it, preserving paths. Do not use the loopback test client as the publisher.
4. Run `org.filadh.distribution.PublishUpdateSite` using `distribution/target/classes` plus the generated classpath, followed by the absolute `manifest.json` path, publisher Fiji root and **`--confirm-publish=FilAdh`**. The uploader verifies payload hashes and uses the standard ImageJ WebDAV upload (`webdav:Guillermo_Rey`, directory `.`). Enter credentials only through its normal authentication prompt. This is the step that publishes, and it was not executed here.
5. After a successful upload, enable `https://sites.imagej.net/FilAdh/` in another clean Fiji through Help → Update, install and restart. Check menu commands, platform selection, model paths and inference. Validate a subsequent update before announcing the release.

Do not copy the local site's files straight onto the server or upload only the plugin JAR. The Updater must preserve the explicit model dependencies and platform records. Future software releases also require updating the version metadata in the root and maintainer projects; the current tooling is scoped to 4.2.0.
