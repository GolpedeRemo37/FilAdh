package org.filadh.fiji.v41;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Allocates readable job directories without overwriting another run. */
final class JobFolders {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.ROOT);

    private JobFolders() {}

    static File create(File destination) throws IOException {
        return create(destination.toPath(), LocalDate.now()).toFile();
    }

    static Path create(Path destination, LocalDate date) throws IOException {
        Files.createDirectories(destination);
        String name = "Work_" + DATE.format(date);
        for (int number = 1; ; number++) {
            String suffix = number == 1 ? "" : String.format(Locale.ROOT, "_%02d", number);
            try {
                return Files.createDirectory(destination.resolve(name + suffix));
            } catch (FileAlreadyExistsException occupied) {
                // Creating the directory is atomic, including across simultaneous Fiji processes.
            }
        }
    }
}
