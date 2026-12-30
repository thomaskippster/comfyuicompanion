package de.tki.comfyuicompanion.service.companion;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Finds a real Python 3 interpreter for local Whisper. On Windows this includes
 * the configured ComfyUI Python, portable {@code python_embeded}, and venvs,
 * and it skips the Microsoft Store stub.
 */
public final class PixelPythonFinder {

    private PixelPythonFinder() {
    }

    /**
     * @param configuredPython path from Settings, or blank
     * @param comfyUiPath      ComfyUI root, or blank
     * @return a Python that can run {@code import sys}, or null
     */
    public static Path findUsable(String configuredPython, String comfyUiPath) {
        Path incompatible = null;
        for (Path candidate : candidates(configuredPython, comfyUiPath, isWindows())) {
            if (!canRun(candidate)) {
                continue;
            }
            if (compatible(candidate)) {
                lastIncompatible = null;
                return candidate.toAbsolutePath();
            }
            if (incompatible == null) {
                incompatible = candidate;
            }
        }
        Path launched = windowsPyLauncher();
        if (launched != null && compatible(launched)) {
            lastIncompatible = null;
            return launched;
        }
        if (launched != null && incompatible == null) {
            incompatible = launched;
        }
        lastIncompatible = incompatible;
        return null;
    }

    private static volatile Path lastIncompatible;

    /** Python that ran but was older than 3.11, if that is why none was chosen. */
    public static Path lastIncompatible() {
        return lastIncompatible;
    }

    static boolean compatible(Path python) {
        int[] version = version(python);
        return version != null && version[0] == 3 && version[1] >= 11;
    }

    static int[] version(Path python) {
        if (python == null || !Files.isRegularFile(python) || looksLikeStoreStub(python)) {
            return null;
        }
        try {
            Process process = new ProcessBuilder(python.toAbsolutePath().toString(), "-c",
                    "import sys; print(sys.version_info[0]); print(sys.version_info[1])")
                    .redirectErrorStream(true).start();
            if (!process.waitFor(8, TimeUnit.SECONDS) || process.exitValue() != 0) {
                process.destroyForcibly();
                return null;
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String major = reader.readLine();
                String minor = reader.readLine();
                if (major == null || minor == null) {
                    return null;
                }
                return new int[]{Integer.parseInt(major.trim()), Integer.parseInt(minor.trim())};
            }
        } catch (Exception ex) {
            return null;
        }
    }

    static boolean isEmbeddable(Path python) {
        if (python == null) {
            return false;
        }
        Path dir = python.toAbsolutePath().getParent();
        if (dir == null || !Files.isDirectory(dir)) {
            return false;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "python*._pth")) {
            return stream.iterator().hasNext();
        } catch (Exception ex) {
            return false;
        }
    }

    static List<Path> candidates(String configuredPython, String comfyUiPath, boolean windows) {
        Set<Path> found = new LinkedHashSet<>();
        addIfPresent(found, configuredPython);
        addComfyPythons(found, comfyUiPath, windows);
        addIfPresent(found, Path.of(System.getProperty("user.home"), ".comfyui-companion",
                "python_embeded", windows ? "python.exe" : "python").toString());
        addIfPresent(found, Path.of(System.getProperty("user.home"), ".comfyui-companion",
                "python_embeded", "python.exe").toString());
        if (windows) {
            addWindowsInstalls(found);
        }
        addPathPythons(found, windows);
        if (!windows) {
            addIfPresent(found, "/usr/bin/python3");
            addIfPresent(found, "/usr/local/bin/python3");
        }
        List<Path> usableLooking = new ArrayList<>();
        for (Path path : found) {
            if (!looksLikeStoreStub(path)) {
                usableLooking.add(path);
            }
        }
        return usableLooking;
    }

    static boolean looksLikeStoreStub(Path path) {
        if (path == null) {
            return false;
        }
        String text = path.toAbsolutePath().toString().replace('\\', '/').toLowerCase(Locale.ROOT);
        return text.contains("/windowsapps/");
    }

    static boolean canRun(Path python) {
        if (python == null || !Files.isRegularFile(python) || looksLikeStoreStub(python)) {
            return false;
        }
        try {
            Process process = new ProcessBuilder(python.toAbsolutePath().toString(), "-c",
                    "import sys; print(sys.executable)").redirectErrorStream(true).start();
            if (!process.waitFor(8, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return false;
            }
            if (process.exitValue() != 0) {
                return false;
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line = reader.readLine();
                return line != null && !line.isBlank();
            }
        } catch (Exception ex) {
            return false;
        }
    }

    static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    private static void addComfyPythons(Set<Path> found, String comfyUiPath, boolean windows) {
        if (comfyUiPath == null || comfyUiPath.isBlank()) {
            return;
        }
        Path root = Path.of(comfyUiPath);
        Path parent = root.getParent();
        Path grand = parent == null ? null : parent.getParent();
        String[] venvNames = {".venv", "venv"};
        for (Path base : new Path[]{root, parent, grand}) {
            if (base == null) {
                continue;
            }
            for (String venv : venvNames) {
                if (windows) {
                    addIfPresent(found, base.resolve(venv).resolve("Scripts").resolve("python.exe").toString());
                } else {
                    addIfPresent(found, base.resolve(venv).resolve("bin").resolve("python3").toString());
                    addIfPresent(found, base.resolve(venv).resolve("bin").resolve("python").toString());
                }
            }
            if (windows) {
                addIfPresent(found, base.resolve("python_embeded").resolve("python.exe").toString());
                addIfPresent(found, base.resolve("python_embedded").resolve("python.exe").toString());
            } else {
                addIfPresent(found, base.resolve("python_embeded").resolve("bin").resolve("python3").toString());
            }
        }
        if (windows) {
            addIfPresent(found, root.resolve("python.exe").toString());
        }
    }

    private static void addWindowsInstalls(Set<Path> found) {
        String local = System.getenv("LOCALAPPDATA");
        if (local != null) {
            Path programs = Path.of(local, "Programs", "Python");
            addPythonExesUnder(found, programs);
        }
        addPythonExesUnder(found, Path.of("C:\\Python312"));
        addIfPresent(found, "C:\\Python312\\python.exe");
        addIfPresent(found, "C:\\Python311\\python.exe");
        addIfPresent(found, "C:\\Python310\\python.exe");
        addIfPresent(found, "C:\\Program Files\\Python312\\python.exe");
        addIfPresent(found, "C:\\Program Files\\Python311\\python.exe");
    }

    private static void addPythonExesUnder(Set<Path> found, Path folder) {
        if (folder == null || !Files.isDirectory(folder)) {
            return;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder)) {
            for (Path child : stream) {
                addIfPresent(found, child.resolve("python.exe").toString());
            }
        } catch (Exception ignored) {
        }
        addIfPresent(found, folder.resolve("python.exe").toString());
    }

    private static void addPathPythons(Set<Path> found, boolean windows) {
        String path = System.getenv("PATH");
        if (path == null) {
            return;
        }
        String[] names = windows ? new String[]{"python.exe", "python3.exe"} : new String[]{"python3", "python"};
        for (String dir : path.split(java.util.regex.Pattern.quote(System.getProperty("path.separator")))) {
            if (dir == null || dir.isBlank()) {
                continue;
            }
            for (String name : names) {
                addIfPresent(found, Path.of(dir, name).toString());
            }
        }
    }

    private static Path windowsPyLauncher() {
        if (!isWindows()) {
            return null;
        }
        try {
            Process process = new ProcessBuilder("py", "-3", "-c", "import sys; print(sys.executable)")
                    .redirectErrorStream(true).start();
            if (!process.waitFor(8, TimeUnit.SECONDS) || process.exitValue() != 0) {
                process.destroyForcibly();
                return null;
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line = reader.readLine();
                if (line == null || line.isBlank()) {
                    return null;
                }
                Path python = Path.of(line.trim());
                return canRun(python) ? python : null;
            }
        } catch (Exception ex) {
            return null;
        }
    }

    private static void addIfPresent(Set<Path> found, String raw) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        Path path = Path.of(raw.trim());
        if (Files.isRegularFile(path)) {
            found.add(path.toAbsolutePath().normalize());
        }
    }
}
