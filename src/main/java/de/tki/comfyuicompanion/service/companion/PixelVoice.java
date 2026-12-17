package de.tki.comfyuicompanion.service.companion;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Local English speech. Windows uses the installed speech engine, macOS uses say,
 * and Linux uses espeak-ng when it is already on the machine. Nothing is uploaded.
 */
public final class PixelVoice {

    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "PixelVoice");
        thread.setDaemon(true);
        return thread;
    });

    public void speak(String text) {
        String spoken = text == null ? "" : text.trim();
        if (spoken.isEmpty()) {
            return;
        }
        executor.execute(() -> speakNow(spoken));
    }

    public void listen(int seconds, java.util.function.Consumer<String> heard) {
        executor.execute(() -> {
            String text = listenNow(Math.max(3, Math.min(seconds, 8)));
            if (heard != null) {
                javax.swing.SwingUtilities.invokeLater(() -> heard.accept(text));
            }
        });
    }

    public void close() {
        executor.shutdownNow();
    }

    static void speakNow(String text) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        try {
            if (os.contains("win")) {
                run(windowsSpeak(text), 20);
            } else if (os.contains("mac")) {
                run(List.of("say", "-v", "Samantha", text), 20);
            } else {
                run(List.of("espeak-ng", "-v", "en-us", "-s", "150", text), 20);
            }
        } catch (Exception ignored) {
            // A missing local voice leaves the written line in the bubble.
        }
    }

    static String listenNow(int seconds) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        try {
            if (os.contains("win")) {
                return run(windowsListen(seconds), seconds + 6).trim();
            }
        } catch (Exception ignored) {
            return "";
        }
        return "";
    }

    private static List<String> windowsSpeak(String text) throws Exception {
        Path file = Files.createTempFile("pixel-say-", ".txt");
        Files.writeString(file, text, StandardCharsets.UTF_8);
        String script = """
                Add-Type -AssemblyName System.Speech
                $synth = New-Object System.Speech.Synthesis.SpeechSynthesizer
                try { $synth.SelectVoiceByHints([System.Speech.Synthesis.VoiceGender]::NotSet, [System.Speech.Synthesis.VoiceAge]::Adult, 0, [cultureinfo]'en-US') } catch {}
                $synth.Speak((Get-Content -Raw -LiteralPath '%s'))
                """.formatted(file.toAbsolutePath().toString().replace("'", "''"));
        return powershell(script);
    }

    private static List<String> windowsListen(int seconds) {
        String script = """
                Add-Type -AssemblyName System.Speech
                $engine = New-Object System.Speech.Recognition.SpeechRecognitionEngine
                $engine.SetInputToDefaultAudioDevice()
                $engine.LoadGrammar((New-Object System.Speech.Recognition.DictationGrammar))
                $result = $engine.Recognize([TimeSpan]::FromSeconds(%d))
                if ($null -ne $result) { $result.Text }
                """.formatted(seconds);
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

    private static String run(List<String> command, int timeoutSeconds) throws Exception {
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        if (!process.waitFor(timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS)) {
            process.destroyForcibly();
            return "";
        }
        return new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    }
}
