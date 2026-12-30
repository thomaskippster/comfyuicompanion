package de.tki.comfyuicompanion.service.companion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PixelPythonFinderTest {

    @TempDir
    Path temp;

    @Test
    void findsPortableAndVenvPythonBesideComfyUI() throws Exception {
        Path comfy = temp.resolve("ComfyUI_windows_portable").resolve("ComfyUI");
        Files.createDirectories(comfy);
        Files.writeString(comfy.resolve("main.py"), "print('comfy')\n");
        Path embedded = temp.resolve("ComfyUI_windows_portable").resolve("python_embeded");
        Files.createDirectories(embedded);
        Path python = embedded.resolve("python.exe");
        Files.writeString(python, "fake");
        Path venvPython = comfy.resolve(".venv").resolve("Scripts").resolve("python.exe");
        Files.createDirectories(venvPython.getParent());
        Files.writeString(venvPython, "fake");

        List<Path> found = PixelPythonFinder.candidates("", comfy.toString(), true);
        assertTrue(found.stream().anyMatch(path -> path.equals(python.toAbsolutePath().normalize())));
        assertTrue(found.stream().anyMatch(path -> path.equals(venvPython.toAbsolutePath().normalize())));
    }

    @Test
    void skipsTheMicrosoftStoreStub() {
        Path stub = Path.of("C:\\Users\\me\\AppData\\Local\\Microsoft\\WindowsApps\\python.exe");
        assertTrue(PixelPythonFinder.looksLikeStoreStub(stub));
        assertFalse(PixelPythonFinder.canRun(stub));
        Path real = Path.of("/usr/bin/python3");
        assertFalse(PixelPythonFinder.looksLikeStoreStub(real));
    }

    @Test
    void localPython3CanRunAndMeetsWhisperVersion() {
        Path python = PixelPythonFinder.findUsable("", "");
        assertTrue(python != null && PixelPythonFinder.canRun(python), "Python 3.11+ should be available for Whisper");
        assertTrue(PixelPythonFinder.compatible(python));
        int[] version = PixelPythonFinder.version(python);
        assertTrue(version[0] > 3 || version[1] >= 11);
    }

    @Test
    void copiedEmbeddablePthEnablesSiteWithoutTouchingTheOriginal(@TempDir Path packages) {
        String original = """
                python312.zip
                .

                # Uncomment to run site.main() automatically
                #import site
                """;
        String rewritten = PixelWhisperInstall.rewriteCopiedPth(
                original + "C:\\Users\\thoma\\.comfyui-companion\\ComfyUI\n");
        assertTrue(rewritten.contains("import site"));
        assertFalse(rewritten.contains("#import site"));
        assertFalse(rewritten.contains("ComfyUI"));
        assertTrue(PixelWhisperInstall.skipEmbeddableDirectory(
                Path.of("C:/python_embeded"), Path.of("C:/python_embeded/Lib")));
        assertFalse(PixelWhisperInstall.skipEmbeddableDirectory(
                Path.of("C:/python_embeded"), Path.of("C:/python_embeded")));
        String cleaned = PixelWhisperInstall.removeAddedPackagesPath(
                original + packages.toAbsolutePath() + "\n", packages);
        assertFalse(cleaned.contains(packages.toAbsolutePath().toString()));
        assertTrue(cleaned.contains("#import site"));
    }

    @Test
    void pipInstallUsesTheIsolatedInterpreter() {
        List<String> command = PixelWhisperInstall.pipInstallCommand(Path.of("/tmp/pixel-runtime/bin/python"));
        assertEquals(Path.of("/tmp/pixel-runtime/bin/python").toAbsolutePath().toString(), command.get(0));
        assertFalse(command.contains("--target"));
        assertTrue(command.contains("faster-whisper==1.2.1"));
        assertTrue(command.contains("av==18.1.1"));
        assertFalse(command.contains("torch"));
    }

    @Test
    void consentChoiceIsRemembered() {
        PixelWhisperConsent.Choice before = PixelWhisperConsent.current();
        try {
            PixelWhisperConsent.remember(PixelWhisperConsent.Choice.DECLINED);
            assertEquals(PixelWhisperConsent.Choice.DECLINED, PixelWhisperConsent.current());
            PixelWhisperConsent.remember(PixelWhisperConsent.Choice.ACCEPTED);
            assertTrue(PixelWhisperConsent.accepted());
        } finally {
            if (before == PixelWhisperConsent.Choice.UNKNOWN) {
                try {
                    Files.deleteIfExists(PixelWhisperConsent.file());
                } catch (Exception ignored) {
                }
            } else {
                PixelWhisperConsent.remember(before);
            }
        }
    }

    @Test
    void recognitionFollowsTheUserLanguage() {
        String previous = System.getProperty("pixel.stt.language");
        System.clearProperty("pixel.stt.language");
        try {
            String expected = java.util.Locale.getDefault().getLanguage();
            if (expected == null || expected.isBlank()) {
                expected = "auto";
            }
            assertEquals(expected.toLowerCase(), PixelSpeechRecognizer.preferredLanguage());
        } finally {
            if (previous != null) {
                System.setProperty("pixel.stt.language", previous);
            }
        }
    }
}
