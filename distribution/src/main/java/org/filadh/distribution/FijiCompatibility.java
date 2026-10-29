package org.filadh.distribution;

import com.google.gson.GsonBuilder;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.jar.JarFile;
import net.imagej.updater.*;
import net.imagej.updater.util.*;

/** Read-only remote checks and isolated local installation. Has no upload operation. */
public final class FijiCompatibility {
    public static final int NOT_PUBLISHED = 4;
    public static void main(String[] args) throws Exception {
        try {
            switch (args[0]) {
                case "update-core" -> updateCore(Path.of(args[1]));
                case "install-published" -> installPublished(Path.of(args[1]), UpdateSiteTool.URL);
                case "install-local-publication" -> installLocalPublication(Path.of(args[1]), Path.of(args[2]));
                case "fetch-assets" -> fetchAssets(Path.of(args[1]), UpdateSiteTool.URL);
                case "check-published" -> requirePublication(remoteIndex(Path.of(args[1]), UpdateSiteTool.URL));
                case "inventory" -> inventory(Path.of(args[1]), Path.of(args[2]));
                default -> throw new IllegalArgumentException("Unknown compatibility command");
            }
        } catch (NotPublished missing) {
            System.err.println("FILADH_NOT_PUBLISHED: " + missing.getMessage());
            System.exit(NOT_PUBLISHED);
        }
    }

    static final class NotPublished extends IOException {
        NotPublished(String message) { super(message); }
    }

    static URI allowedSite(String address) throws IOException {
        URI uri = URI.create(address);
        boolean local = "http".equals(uri.getScheme()) && Set.of("localhost", "127.0.0.1", "[::1]").contains(uri.getHost());
        if ((!UpdateSiteTool.URL.equals(address) && !local) || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null)
            throw new IOException("Only the public FilAdh site or a loopback fixture is allowed");
        if (!address.endsWith("/")) throw new IOException("Site URL must end with /");
        return uri;
    }

    private static final class StrictCollection extends FilesCollection {
        StrictCollection(Path root) { super(root.toFile()); }
        @Override public String downloadIndexAndChecksum(Progress progress) {
            try {
                String warning = super.downloadIndexAndChecksum(progress);
                if (!warning.isBlank()) throw new IOException(warning);
                return warning;
            } catch (Exception failure) { throw new IllegalStateException("Cannot refresh Fiji indexes", failure); }
        }
    }

    private static final class Client extends CommandLine {
        final FilesCollection records;
        Client(Path root) throws Exception {
            super(root.toFile(), 100);
            files = new StrictCollection(root);
            records = files;
            files.read();
            files.setActivePlatforms(files.platform());
        }
        void updateAndVerify(String site, List<String> requested) throws Exception {
            update(new ArrayList<>(requested));
            List<String> paths = new ArrayList<>();
            for (FileObject file : files) if (file.isActivePlatform(files) && file.current != null &&
                    (site == null || site.equals(file.updateSite)) && Files.exists(UpdateSiteTool.inside(files.getAppRoot().toPath(), file.filename)))
                paths.add(file.filename);
            Checksummer scanner = new Checksummer(files, new StderrProgress());
            if (scanner.getCachedChecksums() != null) for (String path : paths) scanner.getCachedChecksums().remove(path);
            scanner.updateFromLocal(paths);
            for (FileObject file : files) if (file.isActivePlatform(files) && file.updateSite != null &&
                    (site == null || site.equals(file.updateSite)) &&
                    (file.getStatus() == FileObject.Status.UPDATEABLE || file.getStatus() == FileObject.Status.MODIFIED || file.getStatus() == FileObject.Status.NEW ||
                     site != null && file.current != null && file.getStatus() != FileObject.Status.INSTALLED))
                throw new IOException("Updater did not install cleanly: " + file.filename + " = " + file.getStatus());
            files.write();
        }
    }

    public static void updateCore(Path root) throws Exception {
        Client client = new Client(root);
        if (client.records.getUpdateSite(UpdateSiteTool.SITE, true) != null)
            throw new IOException("Core baseline must be a clean Fiji without FilAdh");
        client.updateAndVerify(null, List.of());
        System.out.println("FIJI_CORE_UPDATED");
    }

    public static void installPublished(Path root, String address) throws Exception {
        allowedSite(address);
        // Check publication independently, so an empty site cannot pass as a successful install.
        FilesCollection remote = remoteIndex(root, address);
        requirePublication(remote);
        Client client = new Client(root);
        UpdateSite site = client.records.getUpdateSite(UpdateSiteTool.SITE, true);
        if (site == null) site = client.records.addUpdateSite(UpdateSiteTool.SITE, address, null, null, 0);
        site.setURL(address); site.setTimestamp(0); site.setActive(true);
        client.records.write();
        List<String> requested = new ArrayList<>();
        for (FileObject file : remote) if (file.current != null) requested.add(file.filename);
        client.updateAndVerify(UpdateSiteTool.SITE, requested);
        if (!Files.isRegularFile(root.resolve("plugins/FilAdh_Fiji.jar"))) throw new IOException("Published plugin was not installed");
        System.out.println("PUBLISHED_FILADH_INSTALLED");
    }

    static FilesCollection remoteIndex(Path root, String address) throws Exception {
        allowedSite(address);
        FilesCollection remote = new FilesCollection(root.toFile());
        remote.addUpdateSite(UpdateSiteTool.SITE, address, null, null, 0);
        XMLFileDownloader downloader = new XMLFileDownloader(remote, List.of(UpdateSiteTool.SITE));
        downloader.start(true);
        if (!downloader.getWarnings().isEmpty()) throw new IOException(downloader.getWarnings());
        return remote;
    }

    static void requirePublication(FilesCollection remote) throws IOException {
        FileObject plugin = remote.get("plugins/FilAdh_Fiji.jar");
        if (plugin == null || plugin.current == null) throw new NotPublished("The site has no current plugins/FilAdh_Fiji.jar");
        int models = 0, engines = 0;
        for (FileObject file : remote) if (file.current != null) {
            if (file.filename.startsWith("models/FilAdhExact/") && file.filename.endsWith(".pt")) models++;
            if (file.filename.startsWith("engines/") && file.filename.endsWith(".jar")) engines++;
        }
        if (models < 4 || engines == 0) throw new IOException("Published FilAdh is incomplete: " + models + " models, " + engines + " engine files");
    }

    /** Fetch model/backend assets, verifying the official index's content checksums. */
    public static void fetchAssets(Path destination, String address) throws Exception {
        if (Files.exists(destination)) throw new IOException("Use a new asset directory");
        FilesCollection remote = remoteIndex(destination, address);
        requirePublication(remote);
        HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(45)).build();
        List<Map<String, Object>> evidence = new ArrayList<>();
        for (FileObject file : remote) if (file.current != null &&
                (file.filename.startsWith("models/FilAdhExact/") || file.filename.startsWith("engines/"))) {
            Path path = UpdateSiteTool.inside(destination, file.filename);
            Files.createDirectories(path.getParent());
            URI source = allowedSite(address).resolve(file.filename + "-" + file.current.timestamp);
            HttpResponse<Path> response = http.send(HttpRequest.newBuilder(source).timeout(Duration.ofMinutes(10)).GET().build(), HttpResponse.BodyHandlers.ofFile(path));
            if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode() + " for " + source);
            String checksum = UpdaterUtil.getDigest(file.filename, path.toFile());
            if (!checksum.equals(file.current.checksum)) throw new IOException("Published asset checksum mismatch: " + file.filename);
            evidence.add(Map.of("path", file.filename, "source", source.toString(), "sha256", UpdateSiteTool.sha256(path), "updaterChecksum", checksum));
        }
        Files.writeString(destination.resolve("downloaded-assets.json"), new GsonBuilder().setPrettyPrinting().create().toJson(evidence));
    }

    static void installLocalPublication(Path root, Path directory) throws Exception {
        var server = com.sun.net.httpserver.HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try {
                Path file = UpdateSiteTool.inside(directory, exchange.getRequestURI().getPath().substring(1));
                if (!Files.isRegularFile(file)) { exchange.sendResponseHeaders(404, -1); return; }
                exchange.sendResponseHeaders(200, Files.size(file));
                try (var stream = exchange.getResponseBody()) { Files.copy(file, stream); }
            } finally { exchange.close(); }
        });
        server.start();
        try { installPublished(root, "http://127.0.0.1:" + server.getAddress().getPort() + "/"); }
        finally { server.stop(0); }
    }

    public static void inventory(Path root, Path output) throws Exception {
        List<Map<String, String>> jars = new ArrayList<>();
        for (String folder : List.of("jars", "plugins")) for (Path path : UpdateSiteTool.jars(root.resolve(folder))) {
            String version = "";
            try (JarFile jar = new JarFile(path.toFile())) {
                if (jar.getManifest() != null) version = Objects.toString(jar.getManifest().getMainAttributes().getValue("Implementation-Version"), "");
            }
            jars.add(Map.of("path", root.relativize(path).toString().replace('\\','/'), "version", version, "sha256", UpdateSiteTool.sha256(path)));
        }
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("java", System.getProperty("java.version")); report.put("javaVendor", System.getProperty("java.vendor"));
        report.put("os", System.getProperty("os.name")); report.put("architecture", System.getProperty("os.arch"));
        report.put("gitCommit", System.getenv("GITHUB_SHA")); report.put("libraries", jars);
        if (Files.isRegularFile(root.resolve("db.xml.gz"))) report.put("updaterIndexSha256", UpdateSiteTool.sha256(root.resolve("db.xml.gz")));
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.writeString(output, new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n");
    }
}
