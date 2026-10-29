# Installation and runtime

FilAdh 4.2 requires Fiji running on **Java 21–25**. In Fiji, use Help → About Plugins → Java Properties to check the running Java version. A Fiji installation bundled with Java 8 cannot load these classes. Use the current Fiji distribution and update its core libraries before installing this release.

The build baseline is Fiji 2.18.0: ImageJ 1.54p, ImgLib2 8.0.0 and Bio-Formats 8.5.0. The supplied local Fiji used for earlier releases has ImgLib2 7.1.4 and Bio-Formats 8.0.0-SNAPSHOT, so its Java runtime and library set should not be treated as the baseline for this release.

## Install from the Update Site

The 4.2.0 package is prepared and has passed a local Updater installation test. **It has not been uploaded.** The following steps apply after the maintainer publishes the release:

1. In Fiji, choose **Help → Update…** and then **Manage update sites**.
2. Enable **FilAdh**. If it is not listed, choose **Add unlisted site**, enter the name `FilAdh` and URL `https://sites.imagej.net/FilAdh/`, and enable it. End users do not need an upload account or password.
3. Close the site list, apply the changes, and restart Fiji.
4. Open **Plugins → FilAdh → FilAdh** or **FilAdh Classifier**.

The Updater installs `plugins/FilAdh_Fiji.jar`, three additional Java libraries under `jars/`, all four weights under `models/FilAdhExact/`, and the matching engine under `engines/`. Other dependencies come from Fiji's own sites. Do not install the source JAR as a plugin. Keep the model and engine directories in their installed locations; renaming them prevents the runner from finding its assets.

The original DJL backend downloads native LibTorch components when it first runs. Allow network access for that initialization. Later runs use the local cache. Model weights are distributed with the Update Site payload and do not need a separate GitHub download. A fresh native-cache initialization passed the Windows CPU compatibility check on 29 October 2026; this does not establish first-use behavior on other platforms.

## Platform status

| Platform | Package | Runtime validation for this distribution |
| --- | --- | --- |
| Windows x86-64 | Included | CPU smoke test passed on JDK 21, fresh Fiji Latest |
| Linux x86-64 | Included | Not executed |
| Linux ARM64 | Included | Not executed |
| macOS Apple Silicon | Included | Not executed |
| macOS Intel; Windows ARM64 | No matching engine supplied | Not supported by this package |

Platform tags limit which engine the Updater installs. A folder name containing `cpu-gpu` does not establish that GPU inference works; the executed tests used CPU. The native cache used by those tests reports LibTorch 1.13.1 with DJL 0.22.1, despite the existing engine directory's `2.0.0` identifier.

## Development installation

For a development installation, put `FilAdh_Fiji.jar` under Fiji's `plugins/` and ensure that the Maven runtime dependencies, `models/FilAdhExact` and the selected `engines/` directory are available. Keep only one installed FilAdh JAR and one JDLL version. Do not replace individual core Fiji libraries by hand to mix releases. Restart Fiji after changing JARs.

The menu contains Plugins → FilAdh → FilAdh and FilAdh Classifier. Model weights and native LibTorch libraries are separate from the plugin JAR. First-use native downloads need network access unless a compatible local cache has already been provisioned. The validation report states which cache and OS were tested.

For developers, [Maven build instructions](../developer/build.md) explain how to reproduce the JAR without an existing Fiji installation.

Maintainers should use [Update Site preparation and publication](../developer/update-site.md). The instructions follow [ImageJ's official setup guide](https://imagej.net/update-sites/setup#uploading-files-to-your-update-site).
