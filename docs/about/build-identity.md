# Build identity

The JAR reports Implementation-Version 4.2.0. Its classes target Java 21 (class-file major version 65). Fiji registers FilAdh and FilAdh Classifier; no separate Stop command is added to the menu.

All plugin classes are compiled from this project's Java sources. Fiji libraries follow `pom-scijava:45.0.0`, the parent used by the Fiji 2.18.0 release tag. JDLL uses the released 0.6.2 artifact. The four original weights retain their published FilAdh checksums.

See `TEST_REPORT.md` for the executed JDK, inference, output and lifecycle checks. The source ZIP and compiled runtime JAR are delivered separately.
