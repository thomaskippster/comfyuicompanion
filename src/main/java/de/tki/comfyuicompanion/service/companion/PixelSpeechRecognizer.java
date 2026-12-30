package de.tki.comfyuicompanion.service.companion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Local German speech recognition for Pixel. faster-whisper stays on the CPU so
 * ComfyUI keeps the GPU. Windows SAPI is only a fallback.
 */
public final class PixelSpeechRecognizer implements AutoCloseable {

    private static final Logger logger = LoggerFactory.getLogger(PixelSpeechRecognizer.class);
    private static final AtomicBoolean installing = new AtomicBoolean(false);

    private final boolean allowHeavySetup;
    private Process worker;
    private BufferedWriter workerIn;
    private BufferedReader workerOut;
    private volatile String configuredPython = "";
    private volatile String comfyUiPath = "";
    private volatile boolean allowDownload;

    public PixelSpeechRecognizer() {
        this(!PixelVoice.testsSkipHeavySetup());
    }

    PixelSpeechRecognizer(boolean allowHeavySetup) {
        this.allowHeavySetup = allowHeavySetup;
    }

    /**
     * Uses the Python from Settings and the ComfyUI install when looking for Whisper.
     *
     * @param pythonPath configured interpreter, or blank
     * @param comfyPath  ComfyUI root, or blank
     */
    public void configure(String pythonPath, String comfyPath) {
        this.configuredPython = pythonPath == null ? "" : pythonPath.trim();
        this.comfyUiPath = comfyPath == null ? "" : comfyPath.trim();
    }

    /** Talk may download after consent. Wake listening must not. */
    public void setAllowDownload(boolean allowDownload) {
        this.allowDownload = allowDownload;
    }

    public boolean prepared() {
        return PixelWhisperInstall.prepared();
    }

    /**
     * Installs and starts local Whisper without recording. Talk uses this before
     * the microphone opens so setup progress is visible first.
     */
    public boolean prepare() {
        PixelSetupLog.begin();
        PixelSetupLog.status("Starte die Whisper-Einrichtung.",
                "Starting Whisper setup.");
        try {
            boolean ready = ensureWorker();
            if (!ready) {
                PixelSetupLog.line(missingWhisperReason());
            }
            return ready;
        } catch (Exception ex) {
            String message = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            PixelSetupLog.status("Whisper-Einrichtung fehlgeschlagen: " + message,
                    "Whisper setup failed: " + message);
            return false;
        }
    }

    /**
     * Records from the microphone and returns German text, or a visible error.
     *
     * @param seconds  listen window
     * @param cancelled cancelled when wake is paused
     */
    public PixelListenResult listen(int seconds, AtomicBoolean cancelled) {
        Path wav = null;
        try {
            wav = PixelMicrophone.recordUtterance(seconds, cancelled);
            return transcribe(wav);
        } catch (Exception ex) {
            String message = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            if ("no-speech".equals(message)) {
                return PixelListenResult.failed("", "microphone");
            }
            logger.info("Pixel microphone capture failed: {}", message);
            PixelSetupLog.line(visibleMicError(message));
            return PixelListenResult.failed(visibleMicError(message), "microphone");
        } finally {
            if (wav != null) {
                try {
                    Files.deleteIfExists(wav);
                } catch (Exception ignored) {
                }
            }
        }
    }

    /**
     * Transcribes a WAV file. Used by tests and by the live listen path.
     *
     * @param wav 16-bit PCM recording
     */
    public PixelListenResult transcribe(Path wav) {
        if (wav == null || !Files.isRegularFile(wav)) {
            return PixelListenResult.failed("Audiodatei fehlt", "whisper");
        }
        try {
            if (ensureWorker()) {
                workerIn.write(wav.toAbsolutePath().toString());
                workerIn.newLine();
                workerIn.flush();
                String line = workerOut.readLine();
                if (line == null) {
                    stopWorker();
                    return fallbackOrFail(wav, "Whisper-Prozess hat nicht geantwortet", true);
                }
                if (line.startsWith("ERROR")) {
                    return fallbackOrFail(wav, line.substring(5).trim(), true);
                }
                if (line.isBlank() || "EMPTY".equals(line)) {
                    return PixelListenResult.failed("", "whisper");
                }
                return PixelListenResult.heard(line, "whisper");
            }
        } catch (Exception ex) {
            logger.info("Pixel Whisper transcription failed: {}", ex.getMessage());
            stopWorker();
            return fallbackOrFail(wav, ex.getMessage(), true);
        }
        return fallbackOrFail(wav, missingWhisperReason(), true);
    }

    static Path sttRoot() {
        return Path.of(System.getProperty("user.home"), ".comfyui-companion", "stt", "whisper");
    }

    static String preferredLanguage() {
        String override = System.getenv("PIXEL_STT_LANGUAGE");
        if (override != null && !override.isBlank()) {
            return override.trim();
        }
        String property = System.getProperty("pixel.stt.language");
        if (property != null && !property.isBlank()) {
            return property.trim();
        }
        String language = java.util.Locale.getDefault().getLanguage();
        if (language == null || language.isBlank()) {
            language = System.getProperty("user.language", "");
        }
        return language == null || language.isBlank() ? "auto" : language.toLowerCase(Locale.ROOT);
    }

    boolean ensureWorker() throws Exception {
        if (!allowHeavySetup) {
            return false;
        }
        if (worker != null && worker.isAlive() && workerIn != null && workerOut != null) {
            return true;
        }
        if (!installing.compareAndSet(false, true)) {
            return false;
        }
        try {
            Path root = sttRoot();
            Files.createDirectories(root);
            Path script = root.resolve("whisper_worker.py");
            copyWorker(script);
            Path runtime = PixelWhisperInstall.isolatedPython();
            boolean firstSetup = runtime == null || !PixelWhisperInstall.alreadyImportable(runtime);
            if (firstSetup) {
                if (!allowDownload || !PixelWhisperConsent.accepted()) {
                    logger.info("Pixel Whisper skipped: download is not allowed on this listen");
                    return false;
                }
                Path base = resolvePython();
                if (base == null) {
                    logger.info("Pixel Whisper skipped: no compatible Python interpreter");
                    PixelSetupLog.status("Python 3.11 oder neuer fehlt für die Whisper-Installation.",
                            "Python 3.11 or newer is missing for the Whisper installation.");
                    return false;
                }
                PixelSetupLog.begin();
                PixelSetupLog.status("Starte die Whisper-Installation. Der Fortschritt erscheint in dieser Konsole.",
                        "Starting the Whisper installation. Progress appears in this console.");
                runtime = PixelWhisperInstall.ensureReady(base);
            } else {
                Path base = resolvePython();
                if (base != null) {
                    PixelWhisperInstall.cleanupLegacyPth(base);
                }
            }
            PixelSetupLog.begin();
            PixelSetupLog.status("Lade das Whisper-Sprachmodell small. Beim ersten Mal wird es heruntergeladen.",
                    "Loading the Whisper small speech model. The first run downloads it.");
            ProcessBuilder builder = new ProcessBuilder(
                    runtime.toAbsolutePath().toString(), "-u", script.toAbsolutePath().toString());
            builder.environment().put("PIXEL_STT_ROOT", root.toAbsolutePath().toString());
            builder.environment().put("PIXEL_STT_MODEL", "small");
            builder.environment().put("PIXEL_STT_LANGUAGE", preferredLanguage());
            builder.environment().put("PIXEL_STT_COMPUTE", "int8");
            builder.environment().put("HF_HUB_DISABLE_PROGRESS_BARS", "0");
            PixelWhisperInstall.applyRuntimeEnv(builder);
            builder.redirectErrorStream(false);
            worker = builder.start();
            Thread.ofVirtual().name("pixel-whisper-err").start(() -> {
                try (InputStream err = worker.getErrorStream()) {
                    PixelProgressLines.read(err, PixelSetupLog::line);
                } catch (Exception ignored) {
                }
            });
            workerIn = new BufferedWriter(new OutputStreamWriter(worker.getOutputStream(), StandardCharsets.UTF_8));
            workerOut = new BufferedReader(new InputStreamReader(worker.getInputStream(), StandardCharsets.UTF_8));
            String ready = waitForReady(workerOut, 600_000);
            if (ready == null || !ready.contains("READY")) {
                logger.warn("Whisper worker failed to start: {}", ready);
                PixelSetupLog.status("Whisper konnte nicht gestartet werden.",
                        "Whisper could not start.");
                stopWorker();
                return false;
            }
            logger.info("Pixel speech recognition ready: faster-whisper small on CPU ({})", runtime.getFileName());
            PixelSetupLog.status("Whisper ist fertig eingerichtet und bereit.",
                    "Whisper is installed and ready.");
            return true;
        } catch (Exception ex) {
            String message = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            PixelSetupLog.status("Whisper-Einrichtung fehlgeschlagen: " + message,
                    "Whisper setup failed: " + message);
            throw ex;
        } finally {
            installing.set(false);
        }
    }

    @Override
    public void close() {
        stopWorker();
    }

    private PixelListenResult fallbackOrFail(Path wav, String whisperError, boolean whisperUnavailable) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (whisperUnavailable && os.contains("win") && wav != null && Files.isRegularFile(wav)) {
            try {
                String heard = PixelVoice.run(PixelVoice.windowsListenFile(wav), 40).trim();
                if (!heard.isBlank() && !PixelVoice.looksLikeRecognizerError(heard)) {
                    return PixelListenResult.heard(heard, "sapi");
                }
            } catch (Exception ex) {
                logger.info("Windows speech fallback failed: {}", ex.getMessage());
            }
        }
        String reason = whisperError == null || whisperError.isBlank()
                ? missingWhisperReason()
                : whisperError;
        return PixelListenResult.failed(reason, "whisper");
    }

    private String missingWhisperReason() {
        if (!allowHeavySetup) {
            return "Whisper ist in diesem Lauf nicht aktiv";
        }
        if (!PixelWhisperConsent.accepted()) {
            return PixelListenResult.germanUi()
                    ? "Die lokale Spracherkennung ist noch nicht eingerichtet. Bitte Talk drücken und den Download bestätigen."
                    : "Local speech recognition is not set up yet. Press Talk and confirm the download.";
        }
        if (resolvePython() == null) {
            Path old = PixelPythonFinder.lastIncompatible();
            if (old != null) {
                return PixelListenResult.germanUi()
                        ? "Python 3.11 oder neuer wird für Whisper gebraucht. Gefunden wurde eine ältere Version: " + old
                        : "Whisper needs Python 3.11 or newer. An older interpreter was found: " + old;
            }
            return PixelListenResult.germanUi()
                    ? "Python 3.11 fehlt. Pixel nutzt das Python von ComfyUI oder ein installiertes Python 3.11+ für die lokale Whisper-Erkennung."
                    : "Python 3.11 is missing. Pixel uses ComfyUI's Python or a local Python 3.11+ for Whisper.";
        }
        return PixelListenResult.germanUi()
                ? "Lokales Whisper konnte nicht gestartet werden. Prüfe Python und die Internetverbindung für den ersten Modell-Download."
                : "Local Whisper could not start. Check Python and the network for the first model download.";
    }

    private static String visibleMicError(String message) {
        String lower = message.toLowerCase(Locale.ROOT);
        if (lower.contains("unavailable") || lower.contains("mikrofon") || lower.contains("no line")
                || lower.contains("not found")) {
            return PixelListenResult.germanUi()
                    ? "Kein Mikrofon verfügbar. Bitte Aufnahmezugriff und das Standardgerät prüfen."
                    : "No microphone is available. Check recording permission and the default input device.";
        }
        return message;
    }

    private static String waitForReady(BufferedReader out, long timeoutMs) throws Exception {
        final String[] last = {null};
        Thread reader = Thread.ofVirtual().name("pixel-whisper-ready").start(() -> {
            try {
                String line;
                while ((line = out.readLine()) != null) {
                    last[0] = line;
                    if (line.contains("READY") || line.startsWith("ERROR")) {
                        if (line.startsWith("ERROR")) {
                            PixelSetupLog.line(line);
                        }
                        return;
                    }
                    PixelSetupLog.raw(line);
                    logger.debug("Whisper worker: {}", line);
                }
            } catch (Exception ignored) {
            }
        });
        reader.join(timeoutMs);
        if (reader.isAlive()) {
            reader.interrupt();
        }
        return last[0];
    }

    Path resolvePython() {
        Path found = PixelPythonFinder.findUsable(configuredPython, comfyUiPath);
        return found != null ? found : PixelVoice.resolvePython();
    }

    private static void copyWorker(Path target) throws Exception {
        try (InputStream in = PixelSpeechRecognizer.class.getResourceAsStream("/companion/whisper_worker.py")) {
            if (in == null) {
                throw new IllegalStateException("Missing whisper_worker.py on the classpath");
            }
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void stopWorker() {
        try {
            if (workerIn != null) {
                workerIn.write("QUIT\n");
                workerIn.flush();
            }
        } catch (Exception ignored) {
        }
        if (worker != null) {
            worker.destroyForcibly();
        }
        worker = null;
        workerIn = null;
        workerOut = null;
    }
}
