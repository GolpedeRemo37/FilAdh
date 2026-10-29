# Building and testing FilAdh

## Requirements

Install a JDK between 21 and 25 and set `JAVA_HOME` to that JDK. Java 21 is the compilation target on every supported build JDK. Maven Enforcer rejects older Java versions and Java 26 or later; later versions can be added after validation. The wrapper selects Maven 3.9.11. There is no wrapper JAR in the source tree.

Run `mvnw.cmd clean verify` on Windows or `./mvnw clean verify` on other systems. A machine with Maven 3.9 or newer may run `mvn clean verify` directly.

The default tests construct small calibrated images. They check output layout, plane coordinates, repeated review replacement, cleanup and viewer state. They do not need downloaded model weights. Native tests are opt-in so a clean source checkout remains buildable without proprietary acquisition data or large model assets.

## Native integration and memory profiling

Supply the unchanged FilAdh weights and the matching JDLL platform engine. They are runtime assets, not source-build dependencies. For example:

```powershell
.\mvnw.cmd verify "-Dfiladh.nativeTests=true" "-Dfiladh.models=D:/FilAdh/models/FilAdhExact" "-Dfiladh.engines=D:/FilAdh/engines"
```

To include the reference acquisition and run focal adhesions on C3 and actin on C2 at T3, add `-Dfiladh.sample=D:/data/STACK.tif`. The workflow test segments that plane, reloads the exported masks, repeats standalone classification and closes the classifier during native inference. It requires the four-channel, five-frame reference stack; it is not a generic test for arbitrary TIFF files.

Native stress tests repeat analysis of an input, Stop/restart, a folder train and closing/reopening the main plugin during inference. Native tasks are observed before cancellation. They check that the associated worker exits and the processing lock is released. Tests suppress plugin windows with `filadh.layoutTest=true`; they still use the real model runner and weights.

Each native run records `target/native-java<version>/memory.csv`: live Java heap after a requested GC, Windows working set, Windows private bytes, native child-process count, Java thread count and registered reviews. Working set is not the same as live heap. Both the JVM and native allocators can keep committed pages after objects are freed. A leak diagnosis needs a trend across comparable, warmed-up cycles and an inspection of retained references, not a single Task Manager screenshot.

The migration check can compare the recovered legacy actin postprocessing with a reference binary by passing `-Dfiladh.referenceCore=D:/reference/FilAdh-core-4.0.jar`. It compares label arrays for sixteen deterministic fixtures. This optional check does not make that binary a dependency of the source project.

## Dependency and artifact reports

```text
mvn dependency:tree -DoutputFile=docs/dependencies-tree.txt
mvn help:effective-pom -Doutput=target/effective-pom.xml
```

The POM inherits Fiji library versions from SciJava. Do not add independent ImageJ, ImgLib2 or Bio-Formats version overrides to fix a local classpath problem. Update the baseline deliberately and rerun the integration tests.

`target/FilAdh_Fiji.jar` contains FilAdh classes and menu metadata. It does not merge classes from ImageJ, Bio-Formats, JDLL or an older FilAdh JAR. Maven supplies a separate sources JAR. Build outputs belong in release assets or an update site, not the source repository.

## Reproducible release and distribution tooling

The POM fixes `project.build.outputTimestamp`, the manifest implementation date and build identity. The plugin manifest does not add relative dependency paths: Fiji supplies the application classpath. On 28 October, two clean JDK 21 builds produced identical plugin and source JAR hashes. Reproducibility was checked on the same Windows/JDK environment; it is not a claim that all JDK vendors produce identical bytecode.

Use `mvnw.cmd -Pupdate-site clean verify` to also populate `target/runtime-dependencies`. That directory is an input inventory, not a directory to copy wholesale into Fiji. Staging compares it with a clean Fiji and excludes the libraries Fiji supplies. The resolved Maven versions remain unchanged; the fresh Fiji test used its own newer Gson 2.14.0 instead of adding a second Gson 2.10.1.

Build the separate maintainer project with `mvnw.cmd -f distribution/pom.xml verify`. It uses ImageJ Updater 2.0.1 and the WebDAV uploader 0.3.3 from SciJava's dependency management. Neither is added to FilAdh's runtime JAR. Its three tests exercise real local installation and update, arbitrary resource extensions, metadata and platform selection. See [the distribution workflow](update-site.md) for staging commands and the separate publication step.

## Legacy source provenance

The supplied 4.1.20 build contained 34 current Java sources and completed its classes from a retained 4.0 core binary. This project restores the missing domain, image-processing, calibration, measurement and actin postprocessing sources. Four legacy classes needed type reconstruction before compiling from source. Their recovery is recorded here so these files are not mistaken for the authors' original, unmodified source files. If the original development repository is available, its sources should replace the recovered copies after equivalence checks.
