package de.tki.comfyuicompanion.service.companion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import de.tki.comfyuicompanion.client.CompanionHttpClients;

/**
 * Runs faster-whisper from an isolated Pixel runtime. ComfyUI's Python and its
 * {@code python*._pth} files stay unchanged.
 */
public final class PixelWhisperInstall {

    private static final Logger logger = LoggerFactory.getLogger(PixelWhisperInstall.class);
    private static final String GET_PIP = "https://bootstrap.pypa.io/get-pip.py";

    private PixelWhisperInstall() {
    }

    static Path runtimeDir() {
        return PixelSpeechRecognizer.sttRoot().resolve("runtime");
    }

    static Path packagesDir() {
        return PixelSpeechRecognizer.sttRoot().resolve("packages");
    }

    static Path isolatedPython() {
        boolean windows = PixelPythonFinder.isWindows();
        Path venv = runtimeDir().resolve(windows ? "Scripts/python.exe" : "bin/python");
        if (Files.isRegularFile(venv)) {
            return venv;
        }
        Path unixVenv = runtimeDir().resolve("bin/python3");
        if (Files.isRegularFile(unixVenv)) {
            return unixVenv;
        }
        Path copied = runtimeDir().resolve(windows ? "python.exe" : "python");
        if (Files.isRegularFile(copied)) {
            return copied;
        }
        Path copiedWin = runtimeDir().resolve("python.exe");
        return Files.isRegularFile(copiedWin) ? copiedWin : null;
    }

    static boolean prepared() {
        Path python = isolatedPython();
        return python != null && alreadyImportable(python);
    }

    static boolean alreadyImportable(Path python) {
        return runOk(python, List.of("-c", "import faster_whisper, numpy"), 30);
    }

    /**
     * Creates the isolated runtime and installs faster-whisper. Call only after consent.
     *
     * @param basePython a compatible interpreter used only as a template or venv source
     */
    static Path ensureReady(Path basePython) throws Exception {
        if (basePython == null) {
            throw new IllegalStateException("Python 3.11 or newer is required for local Whisper");
        }
        cleanupLegacyPth(basePython);
        PixelSetupLog.begin();
        PixelSetupLog.status("Richte die lokale Whisper-Umgebung ein.",
                "Preparing the local Whisper environment.");
        Path runtime = ensureRuntime(basePython);
        if (alreadyImportable(runtime)) {
            PixelSetupLog.status("Die Whisper-Pakete sind bereits vorhanden.",
                    "Whisper packages are already installed.");
            return runtime;
        }
        ensurePip(runtime);
        PixelSetupLog.status("Lade faster-whisper, PyAV und NumPy. Das kann einige Minuten dauern.",
                "Downloading faster-whisper, PyAV, and NumPy. This can take a few minutes.");
        String output = runStreaming(pipInstallCommand(runtime), 600);
        if (!alreadyImportable(runtime)) {
            PixelSetupLog.status("Die Whisper-Installation ist fehlgeschlagen.",
                    "Whisper installation failed.");
            throw new IllegalStateException("faster-whisper installation failed: " + clip(output));
        }
        logger.info("Pixel installed faster-whisper into {}", runtimeDir());
        PixelSetupLog.status("Die Whisper-Pakete sind installiert.",
                "Whisper packages are installed.");
        return runtime;
    }

    static List<String> pipInstallCommand(Path python) {
        List<String> command = new ArrayList<>();
        command.add(python.toAbsolutePath().toString());
        command.add("-m");
        command.add("pip");
        command.add("install");
        command.add("--disable-pip-version-check");
        command.add("--upgrade");
        command.add("faster-whisper==1.2.1");
        command.add("av==18.1.1");
        command.add("numpy");
        return command;
    }

    static Path ensureRuntime(Path basePython) throws Exception {
        Path existing = isolatedPython();
        if (existing != null && PixelPythonFinder.canRun(existing)) {
            return existing;
        }
        Files.createDirectories(runtimeDir());
        if (PixelPythonFinder.isEmbeddable(basePython)) {
            PixelSetupLog.status("Kopiere die Python-Laufzeit ohne die ComfyUI-Pakete.",
                    "Copying the Python runtime without ComfyUI packages.");
            copyEmbeddable(basePython.getParent(), runtimeDir());
            Path copied = isolatedPython();
            if (copied == null) {
                throw new IllegalStateException("Could not copy the portable Python into Pixel's speech folder");
            }
            enableEmbeddableSite(copied);
            return copied;
        }
        PixelSetupLog.status("Lege eine eigene Python-Umgebung für Whisper an.",
                "Creating an isolated Python environment for Whisper.");
        String output = runStreaming(List.of(basePython.toAbsolutePath().toString(), "-m", "venv",
                runtimeDir().toAbsolutePath().toString()), 120);
        Path created = isolatedPython();
        if (created == null || !PixelPythonFinder.canRun(created)) {
            throw new IllegalStateException("Could not create an isolated Whisper environment: " + clip(output));
        }
        return created;
    }

    static void cleanupLegacyPth(Path python) {
        if (python == null || !PixelPythonFinder.isEmbeddable(python)) {
            return;
        }
        Path dir = python.toAbsolutePath().getParent();
        if (dir == null) {
            return;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "python*._pth")) {
            for (Path pth : stream) {
                String original = Files.readString(pth, StandardCharsets.UTF_8);
                String cleaned = removeAddedPackagesPath(original, packagesDir());
                if (!cleaned.equals(original)) {
                    Files.writeString(pth, cleaned, StandardCharsets.UTF_8);
                    logger.info("Removed Pixel's Whisper packages path from {}", pth.getFileName());
                }
            }
        } catch (Exception ex) {
            logger.info("Could not clean a legacy Python path file: {}", ex.getMessage());
        }
    }

    static String removeAddedPackagesPath(String original, Path packages) {
        if (original == null) {
            return "";
        }
        String packagesLine = packages == null ? "" : packages.toAbsolutePath().toString();
        String packagesAlt = packagesLine.replace('\\', '/');
        StringBuilder out = new StringBuilder();
        for (String line : original.split("\\R", -1)) {
            String trimmed = line.trim();
            if (!packagesLine.isBlank()
                    && (trimmed.equalsIgnoreCase(packagesLine) || trimmed.replace('\\', '/').equalsIgnoreCase(packagesAlt))) {
                continue;
            }
            out.append(line).append('\n');
        }
        return out.toString();
    }

    static void enableEmbeddableSite(Path python) throws Exception {
        Path dir = python.toAbsolutePath().getParent();
        if (dir == null || !Files.isDirectory(dir)) {
            return;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "python*._pth")) {
            for (Path pth : stream) {
                String original = Files.readString(pth, StandardCharsets.UTF_8);
                String updated = rewriteCopiedPth(original);
                if (!updated.equals(original)) {
                    Files.writeString(pth, updated, StandardCharsets.UTF_8);
                }
            }
        }
    }

    static String rewriteCopiedPth(String original) {
        String text = original == null ? "" : original;
        StringBuilder out = new StringBuilder();
        boolean sawSite = false;
        for (String line : text.split("\\R", -1)) {
            String trimmed = line.trim();
            if (trimmed.equals("#import site") || trimmed.equals("# import site")) {
                out.append("import site").append('\n');
                sawSite = true;
                continue;
            }
            if (trimmed.equals("import site")) {
                sawSite = true;
            }
            if (isExternalPath(trimmed)) {
                continue;
            }
            out.append(line).append('\n');
        }
        if (!sawSite) {
            out.append("import site").append('\n');
        }
        return out.toString();
    }

    static boolean skipEmbeddableDirectory(Path source, Path dir) {
        if (source == null || dir == null || source.equals(dir)) {
            return false;
        }
        Path relative = source.relativize(dir);
        if (relative.getNameCount() == 0) {
            return false;
        }
        String first = relative.getName(0).toString();
        return first.equalsIgnoreCase("Lib")
                || first.equalsIgnoreCase("Scripts")
                || first.equalsIgnoreCase("share")
                || first.equalsIgnoreCase("tests")
                || first.equalsIgnoreCase("Include")
                || first.equalsIgnoreCase("__pycache__");
    }

    static boolean isExternalPath(String line) {
        if (line == null) {
            return false;
        }
        String trimmed = line.trim();
        return trimmed.matches("^[A-Za-z]:[\\\\/].*") || trimmed.startsWith("\\\\") || trimmed.startsWith("/");
    }

    private static void copyEmbeddable(Path source, Path target) throws IOException {
        Files.walkFileTree(source, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                if (skipEmbeddableDirectory(source, dir)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                Files.createDirectories(target.resolve(source.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.copy(file, target.resolve(source.relativize(file).toString()), StandardCopyOption.REPLACE_EXISTING);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void ensurePip(Path python) throws Exception {
        if (runOk(python, List.of("-m", "pip", "--version"), 20)) {
            return;
        }
        Path getPip = PixelSpeechRecognizer.sttRoot().resolve("get-pip.py");
        Files.createDirectories(getPip.getParent());
        PixelSetupLog.status("Installiere pip in der Whisper-Umgebung.",
                "Installing pip into the Whisper environment.");
        download(GET_PIP, getPip);
        String output = runStreaming(List.of(python.toAbsolutePath().toString(), getPip.toAbsolutePath().toString(),
                "--disable-pip-version-check"), 180);
        if (!runOk(python, List.of("-m", "pip", "--version"), 20)) {
            throw new IllegalStateException("pip could not be installed for Pixel's isolated Python: " + clip(output));
        }
    }

    private static boolean runOk(Path python, List<String> args, int timeoutSeconds) {
        try {
            List<String> command = new ArrayList<>();
            command.add(python.toAbsolutePath().toString());
            command.addAll(args);
            ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
            applyRuntimeEnv(builder);
            Process process = builder.start();
            process.getInputStream().readAllBytes();
            if (!process.waitFor(timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return false;
            }
            return process.exitValue() == 0;
        } catch (Exception ex) {
            return false;
        }
    }

    static void applyRuntimeEnv(ProcessBuilder builder) {
        builder.environment().put("PYTHONUTF8", "1");
        builder.environment().put("PYTHONIOENCODING", "utf-8");
        builder.environment().put("PYTHONNOUSERSITE", "1");
        builder.environment().put("PYTHONUNBUFFERED", "1");
        builder.environment().put("PIP_PROGRESS_BAR", "on");
        builder.environment().put("PIP_DISABLE_PIP_VERSION_CHECK", "1");
    }

    static String runStreaming(List<String> command, int timeoutSeconds) throws Exception {
        ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
        applyRuntimeEnv(builder);
        Process process = builder.start();
        StringBuilder collected = new StringBuilder();
        Thread drain = Thread.ofVirtual().name("pixel-whisper-setup").start(() -> {
            try (java.io.InputStream in = process.getInputStream()) {
                PixelProgressLines.read(in, line -> {
                    collected.append(line).append('\n');
                    PixelSetupLog.line(line);
                });
            } catch (Exception ignored) {
                // The process was stopped because it ran too long.
            }
        });
        if (!process.waitFor(timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS)) {
            process.destroyForcibly();
        }
        drain.join(2_000);
        return collected.toString().trim();
    }

    private static void download(String url, Path target) throws Exception {
        HttpClient client = CompanionHttpClients.builder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(8))
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMinutes(2))
                .GET()
                .build();
        HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Download failed " + response.statusCode() + " for " + url);
        }
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        try (InputStream in = response.body()) {
            Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
        }
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
    }

    private static String clip(String text) {
        if (text == null) {
            return "";
        }
        String trimmed = text.replace('\n', ' ').trim();
        return trimmed.length() > 240 ? trimmed.substring(0, 240) : trimmed;
    }
}
