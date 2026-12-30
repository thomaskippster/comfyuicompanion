package de.tki.comfyuicompanion.service.companion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.io.ByteArrayOutputStream;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import de.tki.comfyuicompanion.client.CompanionHttpClients;

/**
 * Local speech for Pixel. faster-whisper on the CPU hears German commands, and a
 * warm Kokoro-ONNX process speaks English replies. Windows SAPI, macOS say, and
 * espeak-ng are fallbacks only. Nothing is uploaded.
 */
public final class PixelVoice {

    private static final Logger logger = LoggerFactory.getLogger(PixelVoice.class);
    private static final String MODEL_URL =
            "https://github.com/thewh1teagle/kokoro-onnx/releases/download/model-files-v1.0/kokoro-v1.0.onnx";
    private static final String VOICES_URL =
            "https://github.com/thewh1teagle/kokoro-onnx/releases/download/model-files-v1.0/voices-v1.0.bin";
    private static final AtomicBoolean installing = new AtomicBoolean(false);

    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "PixelVoice");
        thread.setDaemon(true);
        return thread;
    });

    private Process kokoro;
    private BufferedWriter kokoroIn;
    private BufferedReader kokoroOut;
    private final PixelSpeechRecognizer recognizer = new PixelSpeechRecognizer();
    private volatile boolean wakeStopped;
    private volatile boolean wakePaused;
    private volatile Process wakeProcess;
    private final AtomicBoolean listenCancelled = new AtomicBoolean(false);
    private Thread wakeThread;

    /**
     * Points Whisper at the Python from Settings and the ComfyUI folder.
     *
     * @param pythonPath configured interpreter, or blank
     * @param comfyUiPath ComfyUI root, or blank
     */
    public void configurePython(String pythonPath, String comfyUiPath) {
        recognizer.configure(pythonPath, comfyUiPath);
    }

    public boolean whisperPrepared() {
        return PixelWhisperConsent.accepted() && recognizer.prepared();
    }

    public void setAllowDownload(boolean allowDownload) {
        recognizer.setAllowDownload(allowDownload);
    }

    /** Sends Whisper setup progress to the dashboard console. */
    public void setSetupLog(java.util.function.Consumer<String> sink) {
        PixelSetupLog.setSink(sink);
    }

    /**
     * Installs and starts Whisper on the voice thread, then reports success on the EDT.
     *
     * @param done true when Pixel can listen
     */
    public void prepareWhisper(java.util.function.Consumer<Boolean> done) {
        executor.execute(() -> {
            recognizer.setAllowDownload(true);
            boolean ready = recognizer.prepare();
            if (done != null) {
                javax.swing.SwingUtilities.invokeLater(() -> done.accept(ready));
            }
        });
    }

    public void speak(String text) {
        speak(text, null);
    }

    public void speak(String text, Runnable after) {
        String spoken = text == null ? "" : text.trim();
        if (spoken.isEmpty()) {
            if (after != null) {
                after.run();
            }
            return;
        }
        executor.execute(() -> {
            try {
                speakNow(spoken);
            } finally {
                if (after != null) {
                    javax.swing.SwingUtilities.invokeLater(after);
                }
            }
        });
    }

    public void listen(int seconds, java.util.function.Consumer<String> heard) {
        listenResult(seconds, result -> {
            if (heard != null) {
                heard.accept(result.ok() ? result.text() : "");
            }
        });
    }

    /**
     * Listens once and reports either the transcript or a visible failure.
     *
     * @param seconds listen window
     * @param heard   callback on the EDT
     */
    public void listenResult(int seconds, java.util.function.Consumer<PixelListenResult> heard) {
        executor.execute(() -> {
            waitUntilMicrophoneFree();
            listenCancelled.set(false);
            PixelListenResult result = listenNowResult(Math.max(4, Math.min(seconds, 12)));
            if (heard != null) {
                javax.swing.SwingUtilities.invokeLater(() -> heard.accept(result));
            }
        });
    }

    public void close() {
        stopWake();
        stopKokoro();
        recognizer.close();
        executor.shutdownNow();
    }

    void speakNow(String text) {
        if (!PixelConversation.looksGerman(text) && tryKokoro(text)) {
            return;
        }
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        try {
            if (os.contains("win")) {
                run(windowsSpeak(text), 25);
                return;
            }
            if (os.contains("mac")) {
                String voiceName = PixelConversation.looksGerman(text) ? "Anna" : "Samantha";
                run(List.of("say", "-v", voiceName, text), 20);
            } else {
                String voiceName = PixelConversation.looksGerman(text) ? "de" : "en-us";
                run(List.of("espeak-ng", "-v", voiceName, "-s", "150", text), 20);
            }
        } catch (Exception ignored) {
            tryKokoro(text);
        }
    }

    static String listenNow(int seconds) {
        PixelVoice voice = new PixelVoice();
        try {
            PixelListenResult result = voice.listenNowResult(seconds);
            return result.ok() ? result.text() : "";
        } finally {
            voice.close();
        }
    }

    PixelListenResult listenNowResult(int seconds) {
        return recognizer.listen(seconds, listenCancelled);
    }

    private void waitUntilMicrophoneFree() {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(1500);
        while (wakeProcess != null && System.nanoTime() < deadline) {
            sleepQuietly(50);
        }
        sleepQuietly(200);
    }

    static boolean looksLikeRecognizerError(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        return lower.contains("exception") || lower.contains("ausnahme")
                || lower.contains("setinput") || lower.contains("erkennungsmodul")
                || lower.contains("at line");
    }

        /**
        * Listens in the background for the wake word. Tests skip this so they never open the microphone.
        *
        * @param heard each short transcript, on the EDT
        */
        public void startWake(java.util.function.Consumer<String> heard) {
        if (wakeThread != null || testsSkipHeavySetup() || !whisperPrepared()) {
        return;
        }
        wakeStopped = false;
        wakePaused = false;
        wakeThread = Thread.ofVirtual().name("pixel-wake").start(() -> wakeLoop(heard));
        }

        /** Releases the microphone so a command or a spoken reply can use it. */
        public void pauseWake() {
        wakePaused = true;
        listenCancelled.set(true);
        Process current = wakeProcess;
        if (current != null) {
            current.destroyForcibly();
        }
        }

        /** Continues waiting for the wake word. */
        public void resumeWake() {
        wakePaused = false;
        }

        public void stopWake() {
        wakeStopped = true;
        pauseWake();
        }

        private void wakeLoop(java.util.function.Consumer<String> heard) {
        while (!wakeStopped) {
        if (wakePaused) {
            sleepQuietly(250);
            continue;
        }
        try {
            String text = listenWake(6);
            if (looksLikeRecognizerError(text)) {
                text = "";
            }
            String heardText = text;
            if (!wakePaused && !wakeStopped && heardText != null && !heardText.isBlank() && heard != null) {
                javax.swing.SwingUtilities.invokeLater(() -> heard.accept(heardText));
            }
        } catch (Exception ignored) {
            sleepQuietly(400);
        }
        }
        }

        private String listenWake(int seconds) {
        listenCancelled.set(false);
        recognizer.setAllowDownload(false);
        PixelListenResult result = recognizer.listen(seconds, listenCancelled);
        return result.ok() ? result.text() : "";
        }

        private static void sleepQuietly(long millis) {
        try {
        Thread.sleep(millis);
        } catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
        }
        }

        boolean tryKokoro(String text) {
        if (testsSkipHeavySetup()) {
            return false;
        }
        try {
            if (!ensureKokoro()) {
                return false;
            }
            kokoroIn.write(text);
            kokoroIn.newLine();
            kokoroIn.flush();
            String line = kokoroOut.readLine();
            if (line == null || line.startsWith("ERROR") || line.isBlank()) {
                stopKokoro();
                return false;
            }
            Path wav = Path.of(line.trim());
            if (!Files.isRegularFile(wav) || Files.size(wav) < 512) {
                return false;
            }
            playWav(wav);
            Files.deleteIfExists(wav);
            return true;
        } catch (Exception ex) {
            logger.debug("Kokoro speech skipped: {}", ex.getMessage());
            stopKokoro();
            return false;
        }
    }

    boolean ensureKokoro() throws Exception {
        if (kokoro != null && kokoro.isAlive() && kokoroIn != null && kokoroOut != null) {
            return true;
        }
        if (!installing.compareAndSet(false, true)) {
            return false;
        }
        try {
            Path root = ttsRoot();
            Files.createDirectories(root);
            Path model = root.resolve("kokoro-v1.0.onnx");
            Path voices = root.resolve("voices-v1.0.bin");
            Path worker = root.resolve("kokoro_worker.py");
            copyWorker(worker);
            if (!Files.isRegularFile(model) || Files.size(model) < 1_000_000) {
                download(MODEL_URL, model);
            }
            if (!Files.isRegularFile(voices) || Files.size(voices) < 1_000) {
                download(VOICES_URL, voices);
            }
            Path python = resolvePython();
            if (python == null) {
                return false;
            }
            installPythonDeps(python);
            ProcessBuilder builder = new ProcessBuilder(python.toAbsolutePath().toString(), "-u", worker.toAbsolutePath().toString());
            builder.environment().put("PIXEL_KOKORO_MODEL", model.toAbsolutePath().toString());
            builder.environment().put("PIXEL_KOKORO_VOICES", voices.toAbsolutePath().toString());
            builder.environment().put("PIXEL_KOKORO_VOICE", "af_bella");
            builder.environment().put("PIXEL_KOKORO_OUT", root.toAbsolutePath().toString());
            builder.redirectErrorStream(false);
            kokoro = builder.start();
            kokoroIn = new BufferedWriter(new OutputStreamWriter(kokoro.getOutputStream(), StandardCharsets.UTF_8));
            kokoroOut = new BufferedReader(new InputStreamReader(kokoro.getInputStream(), StandardCharsets.UTF_8));
            String ready = kokoroOut.readLine();
            if (ready == null || !ready.contains("READY")) {
                logger.warn("Kokoro worker failed to start: {}", ready);
                stopKokoro();
                return false;
            }
            logger.info("Pixel voice ready: Kokoro-ONNX on CPU ({})", python.getFileName());
            return true;
        } finally {
            installing.set(false);
        }
    }

    static Path ttsRoot() {
        return Path.of(System.getProperty("user.home"), ".comfyui-companion", "tts", "kokoro");
    }

    static boolean testsSkipHeavySetup() {
        return System.getProperty("comfyuicompanion.appdata") != null
                || Boolean.getBoolean("comfyuicompanion.skipPixelTtsDownload")
                || System.getProperty("surefire.test.class.path") != null;
    }

    static Path resolvePython() {
        Path embedded = Path.of(System.getProperty("user.home"), ".comfyui-companion", "python_embeded", "python.exe");
        if (Files.isRegularFile(embedded)) {
            return embedded;
        }
        Path unixEmbedded = Path.of(System.getProperty("user.home"), ".comfyui-companion", "python_embeded", "python");
        if (Files.isRegularFile(unixEmbedded)) {
            return unixEmbedded;
        }
        String path = System.getenv("PATH");
        if (path == null) {
            return null;
        }
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        String[] names = windows ? new String[]{"python.exe", "python3.exe"} : new String[]{"python3", "python"};
        for (String dir : path.split(java.util.regex.Pattern.quote(System.getProperty("path.separator")))) {
            for (String exe : names) {
                Path candidate = Path.of(dir, exe);
                if (Files.isRegularFile(candidate)) {
                    return candidate;
                }
            }
        }
        return null;
    }

    private static void installPythonDeps(Path python) throws Exception {
        run(List.of(python.toAbsolutePath().toString(), "-m", "pip", "install", "--quiet",
                "kokoro-onnx", "soundfile", "numpy"), 180);
    }

    private static void copyWorker(Path target) throws Exception {
        try (InputStream in = PixelVoice.class.getResourceAsStream("/companion/kokoro_worker.py")) {
            if (in == null) {
                throw new IllegalStateException("Missing kokoro_worker.py on the classpath");
            }
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void download(String url, Path target) throws Exception {
        HttpClient client = CompanionHttpClients.builder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(8))
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMinutes(5))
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

    private void stopKokoro() {
        try {
            if (kokoroIn != null) {
                kokoroIn.write("QUIT\n");
                kokoroIn.flush();
            }
        } catch (Exception ignored) {
        }
        if (kokoro != null) {
            kokoro.destroyForcibly();
        }
        kokoro = null;
        kokoroIn = null;
        kokoroOut = null;
    }

    private static void playWav(Path wav) throws Exception {
        try (AudioInputStream stream = AudioSystem.getAudioInputStream(wav.toFile())) {
            Clip clip = AudioSystem.getClip();
            clip.open(stream);
            clip.start();
            long ms = Math.max(250, clip.getMicrosecondLength() / 1000L + 80);
            Thread.sleep(Math.min(ms, 20_000));
            clip.close();
        }
    }

    static List<String> windowsSpeak(String text) throws Exception {
        Path file = Files.createTempFile("pixel-say-", ".txt");
        Files.writeString(file, text, StandardCharsets.UTF_8);
        String culture = PixelConversation.looksGerman(text) ? "de-DE" : "en-US";
        String script = """
                [Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false
                Add-Type -AssemblyName System.Speech
                $synth = New-Object System.Speech.Synthesis.SpeechSynthesizer
                try { $synth.SelectVoiceByHints([System.Speech.Synthesis.VoiceGender]::Female, [System.Speech.Synthesis.VoiceAge]::Adult, 0, [cultureinfo]'%s') } catch {}
                $synth.Rate = 1
                $synth.Speak((Get-Content -Raw -Encoding UTF8 -LiteralPath '%s'))
                """.formatted(culture, file.toAbsolutePath().toString().replace("'", "''"));
        return powershell(script);
    }

    static List<String> windowsListen(int seconds) {
        return windowsListenEngine(seconds, null);
    }

    static List<String> windowsListenFile(Path wav) {
        return windowsListenEngine(20, wav);
    }

    private static List<String> windowsListenEngine(int seconds, Path wav) {
        boolean germanOnly = PixelListenResult.germanUi();
        String cultures = germanOnly ? "@('de-DE')" : "@('de-DE','en-US')";
        String input = wav == null
                ? "$candidate.SetInputToDefaultAudioDevice()"
                : "$candidate.SetInputToWaveFile('" + wav.toAbsolutePath().toString().replace("'", "''") + "')";
        String script = """
                [Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false
                Add-Type -AssemblyName System.Speech
                $engine = $null
                foreach ($culture in %s) {
                  $candidate = $null
                  try {
                    $candidate = New-Object System.Speech.Recognition.SpeechRecognitionEngine ([cultureinfo]$culture)
                    $candidate.InitialSilenceTimeout = [TimeSpan]::FromSeconds(%d)
                    $candidate.BabbleTimeout = [TimeSpan]::FromSeconds(3)
                    $candidate.EndSilenceTimeout = [TimeSpan]::FromMilliseconds(900)
                    %s
                    $candidate.LoadGrammar((New-Object System.Speech.Recognition.DictationGrammar))
                    $engine = $candidate
                    break
                  } catch {
                    if ($null -ne $candidate) { $candidate.Dispose() }
                  }
                }
                if ($null -eq $engine) { exit 0 }
                try {
                  $result = $engine.Recognize()
                  if ($null -ne $result -and -not [string]::IsNullOrWhiteSpace($result.Text)) {
                    [Console]::Out.Write($result.Text)
                  }
                } finally {
                  $engine.Dispose()
                }
                """.formatted(cultures, seconds, input);
        return powershell(script);
    }

    private static List<String> powershell(String script) {
        List<String> command = new ArrayList<>();
        command.add("powershell");
        command.add("-NoProfile");
        command.add("-Command");
        command.add(script);
        return command;
    }

    static String run(List<String> command, int timeoutSeconds) throws Exception {
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        ByteArrayOutputStream sink = new ByteArrayOutputStream();
        Thread drain = Thread.ofVirtual().name("pixel-voice-out").start(() -> {
            try (InputStream in = process.getInputStream()) {
                in.transferTo(sink);
            } catch (IOException ignored) {
                // The process was stopped because it ran too long.
            }
        });
        if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
            process.destroyForcibly();
        }
        drain.join(2_000);
        return decodeOutput(sink.toByteArray());
    }

    /** PowerShell 5 writes UTF-16 when its output is redirected. */
    static String decodeOutput(byte[] raw) {
        if (raw == null || raw.length == 0) {
            return "";
        }
        if (raw.length >= 2 && (raw[0] & 0xFF) == 0xFF && (raw[1] & 0xFF) == 0xFE) {
            return new String(raw, 2, raw.length - 2, StandardCharsets.UTF_16LE).trim();
        }
        int zeros = 0;
        int samples = 0;
        for (int i = 1; i < raw.length && samples < 24; i += 2) {
            samples++;
            if (raw[i] == 0) {
                zeros++;
            }
        }
        String text = zeros >= 4
                ? new String(raw, StandardCharsets.UTF_16LE)
                : new String(raw, StandardCharsets.UTF_8);
        return text.replace("\uFEFF", "").trim();
    }
}
