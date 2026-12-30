package de.tki.comfyuicompanion.ui.companion;

import de.tki.comfyuicompanion.service.companion.AnimeCompanionAdvisor;
import de.tki.comfyuicompanion.service.companion.AnimeCompanionImprover;
import de.tki.comfyuicompanion.service.companion.CompanionAction;
import de.tki.comfyuicompanion.service.companion.CompanionActionRouter;
import de.tki.comfyuicompanion.service.companion.CompanionEnvironmentProbe;
import de.tki.comfyuicompanion.service.companion.CompanionHint;
import de.tki.comfyuicompanion.service.companion.CompanionLanguageModel;
import de.tki.comfyuicompanion.service.companion.CompanionSetupAssembler;
import de.tki.comfyuicompanion.service.companion.CompanionSnapshot;
import de.tki.comfyuicompanion.service.companion.RankedHint;
import de.tki.comfyuicompanion.service.companion.CompanionLearning;
import de.tki.comfyuicompanion.service.companion.SetupSnapshot;
import de.tki.comfyuicompanion.service.companion.CompanionSnoozeStore;
import de.tki.comfyuicompanion.service.companion.LocalCompanionLlm;
import de.tki.comfyuicompanion.service.companion.PixelConversation;
import de.tki.comfyuicompanion.service.companion.PixelListenResult;
import de.tki.comfyuicompanion.service.companion.PixelTurn;
import de.tki.comfyuicompanion.service.companion.PixelWhisperConsent;
import de.tki.comfyuicompanion.service.companion.PixelVoice;
import de.tki.comfyuicompanion.service.companion.PixelWake;
import de.tki.comfyuicompanion.service.impl.ConfigService;
import de.tki.comfyuicompanion.service.impl.LocalGemmaService;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Frame;
import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.event.ComponentAdapter;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runs setup checks and the occasional local suggestion off the UI thread.
 */
public final class AnimeCompanionController {

    private static final Logger logger = LoggerFactory.getLogger(AnimeCompanionController.class);
    static final long SNOOZE_MS = TimeUnit.HOURS.toMillis(6);

    private final ConfigService configService;
    private final CompanionEnvironmentProbe probe;
    private final AnimeCompanionAdvisor advisor = new AnimeCompanionAdvisor();
    private final AnimeCompanionImprover improver = new AnimeCompanionImprover();
    private final CompanionLanguageModel languageModel;
    private final PixelVoice voice = new PixelVoice();
    private final PixelConversation conversation = new PixelConversation();
    private final CompanionActionRouter router = new CompanionActionRouter();
    private final CompanionActionRouter.Targets targets;
    private final CompanionSnoozeStore snooze = new CompanionSnoozeStore();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "AnimeCompanion");
        thread.setDaemon(true);
        return thread;
    });
    private final AtomicBoolean busy = new AtomicBoolean();
    private final AnimeCompanionPanel panel;
    private final MiraOverlay overlay;
    private final CompanionLearning learning = new CompanionLearning();
    private volatile CompanionSnapshot latest = CompanionSnapshot.ready();
    private volatile List<RankedHint> ranked = List.of();
    private volatile boolean checked;
    private volatile Integer lastVramGb;
    private volatile Integer lastRamGb;
    private volatile Boolean lastCpuOnly;
    private volatile boolean rendering;
    private volatile boolean greeted;
    private volatile boolean listening;
    private volatile java.util.function.BooleanSupplier comfyLaunchAttempted = () -> false;
    private long gitCheckedAt;
    private boolean gitAvailable = true;

    public AnimeCompanionController(ConfigService configService,
                                    LocalGemmaService gemmaService,
                                    CompanionEnvironmentProbe probe,
                                    CompanionActionRouter.Targets targets) {
        this.configService = configService;
        this.probe = probe == null ? new CompanionEnvironmentProbe() : probe;
        this.languageModel = new LocalCompanionLlm(gemmaService);
        this.targets = targets;
        if (configService != null) {
            voice.configurePython(configService.getPythonPath(), configService.getComfyUIPath());
        }
        this.panel = new AnimeCompanionPanel(new AnimeCompanionPanel.Listener() {
            @Override
            public void onAction(CompanionAction action) {
                if (panel.currentHint() != null) {
                    learning.accept(panel.currentHint().id());
                    persistLearning();
                }
                router.run(action, targets);
            }

            @Override
            public void onSnooze(String hintId) {
                learning.dismiss(hintId);
                persistLearning();
                snooze.snooze(hintId, System.currentTimeMillis() + SNOOZE_MS);
                persistSnooze();
                publish();
            }

            @Override
            public void onEnabledChanged(boolean enabled) {
                setEnabled(enabled);
            }

            @Override
            public void onMinimalChanged(boolean minimal) {
                saveMinimal(minimal);
                panel.applyPreferences(minimal, scale(), left());
                overlay.setMinimal(minimal);
            }

            @Override
            public void onScaleChanged(int percent) {
                saveScale(percent);
                panel.applyPreferences(minimal(), percent, left());
                revalidateParent();
            }

            @Override
            public void onSideChanged(boolean left) {
                saveSide(left);
                overlay.setOnLeft(left);
                overlay.layoutParts();
            }

            @Override
            public void onShowAll() {
                showAll();
            }

            @Override
            public void onTalk() {
                talk();
            }

            @Override
            public void onAsk(String text) {
                answer(text);
            }
        });
        this.overlay = new MiraOverlay(panel);
        loadSnooze();
        loadLearning();
    }

    public AnimeCompanionPanel panel() {
        return panel;
    }

    public void install(JFrame frame) {
        if (frame == null) {
            return;
        }
        panel.applyPreferences(minimal(), scale(), left());
        overlay.setOnLeft(left());
        overlay.setMinimal(minimal());
        overlay.setAnimations(animations());
        overlay.setReduceMotion(reduceMotion());
        overlay.setWalkAlongBottom(walkAlongBottom());
        overlay.setBubbleWidth(bubbleWidth());
        overlay.setOnBubbleWidthChanged(this::saveBubbleWidth);
        frame.setGlassPane(overlay);
        overlay.setVisible(enabled());
        frame.getRootPane().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent event) {
                overlay.layoutParts();
            }
        });
        frame.addWindowFocusListener(new java.awt.event.WindowFocusListener() {
            @Override
            public void windowGainedFocus(WindowEvent e) {
                overlay.setWindowActive(true);
            }

            @Override
            public void windowLostFocus(WindowEvent e) {
                overlay.setWindowActive(false);
            }
        });
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                stop();
            }

            @Override
            public void windowIconified(WindowEvent e) {
                overlay.setWindowActive(false);
            }

            @Override
            public void windowDeiconified(WindowEvent e) {
                overlay.setWindowActive(true);
            }
        });
        scheduler.schedule(this::refreshChecks, 2, TimeUnit.SECONDS);
        scheduler.scheduleAtFixedRate(this::refreshChecks, 3, 3, TimeUnit.MINUTES);
        scheduler.scheduleAtFixedRate(this::refreshSuggestion, 6, 8, TimeUnit.MINUTES);
        if (enabled() && voice.whisperPrepared()) {
            voice.startWake(this::onWake);
        }
    }

    private java.util.function.Consumer<Boolean> visibilityListener;

    public void setVisibilityListener(java.util.function.Consumer<Boolean> visibilityListener) {
        this.visibilityListener = visibilityListener;
    }

    /** Shows Whisper installation progress in the dashboard console. */
    public void setConsoleSink(java.util.function.Consumer<String> sink) {
        voice.setSetupLog(sink);
    }

    public void keepPlace() {
        overlay.layoutParts();
        overlay.repaint();
    }

    public void setDocked(boolean docked) {
        overlay.setDocked(docked);
    }

    public void setEnabled(boolean enabled) {
        if (configService != null) {
            configService.setAnimeCompanionEnabled(enabled);
        }
        overlay.setVisible(enabled);
        if (enabled) {
            if (voice.whisperPrepared()) {
                voice.startWake(this::onWake);
                voice.resumeWake();
            }
        } else {
            voice.pauseWake();
        }
        if (visibilityListener != null) {
            visibilityListener.accept(enabled);
        }
    }

    public void refreshTheme() {
        panel.refreshTheme();
    }

    public void stop() {
        scheduler.shutdownNow();
        voice.close();
        overlay.setAnimationRunning(false);
        panel.setAnimationRunning(false);
    }

    public void noteHardware(long vramBytes, long ramBytes, boolean nvidiaPresent) {
        if (vramBytes > 0) {
            lastVramGb = (int) Math.max(1, vramBytes / (1024L * 1024L * 1024L));
        }
        if (ramBytes > 0) {
            lastRamGb = (int) Math.max(1, ramBytes / (1024L * 1024L * 1024L));
        }
        lastCpuOnly = !nvidiaPresent || vramBytes <= 0;
    }

    public void watchComfyLaunches(java.util.function.BooleanSupplier comfyLaunchAttempted) {
        this.comfyLaunchAttempted = comfyLaunchAttempted == null ? () -> false : comfyLaunchAttempted;
    }

    private boolean comfyLaunchAttempted() {
        try {
            return comfyLaunchAttempted.getAsBoolean();
        } catch (RuntimeException ex) {
            return false;
        }
    }

    public void noteRendering(boolean rendering) {
        this.rendering = rendering;
        overlay.setPaused(rendering);
    }

    void refreshChecks() {
        if (!busy.compareAndSet(false, true)) {
            return;
        }
        try {
            latest = probe.inspect(configService, gitAvailable());
            checked = true;
            SetupSnapshot setup = CompanionSetupAssembler.assemble(
                    latest, configService, lastVramGb, lastRamGb, lastCpuOnly, rendering, comfyLaunchAttempted());
            ranked = advisor.rank(setup, learning, snooze, System.currentTimeMillis());
            SwingUtilities.invokeLater(this::publish);
        } catch (RuntimeException ex) {
            logger.debug("Companion check skipped: {}", ex.getMessage());
        } finally {
            busy.set(false);
        }
    }

    void refreshSuggestion() {
        if (!checked || rendering || !busy.compareAndSet(false, true)) {
            return;
        }
        try {
            ranked = advisor.phraseTop(ranked, languageModel, !rendering);
            SwingUtilities.invokeLater(this::publish);
        } catch (RuntimeException ex) {
            logger.debug("Companion suggestion skipped: {}", ex.getMessage());
        } finally {
            busy.set(false);
        }
    }

    private void publish() {
        if (!overlay.isVisible() || listening) {
            return;
        }
        RankedHint shown = volunteer();
        if (shown != null && overlay.isExpanded()) {
            panel.present(shown.hint(), Math.max(0, ranked.size() - 1));
            return;
        }
        if (panel.currentHint() != null && "voice".equals(panel.currentHint().id())) {
            return;
        }
        if (!greeted) {
            greeted = true;
            overlay.motion().waveOnce();
            return;
        }
        if (overlay.isExpanded()) {
            panel.presentIdle();
        }
    }

    private RankedHint volunteer() {
        boolean comfyUp = latest != null && latest.comfyReachable();
        for (RankedHint hint : ranked) {
            boolean blocker = "Blocker".equals(hint.category());
            if (comfyUp && hint.score() >= 80 && !"Modelle".equals(hint.category())) {
                return hint;
            }
            if (!comfyUp && blocker && hint.score() >= 400) {
                return hint;
            }
        }
        return null;
    }

    private void talk() {
        if (listening) {
            return;
        }
        listening = true;
        if (configService != null) {
            voice.configurePython(configService.getPythonPath(), configService.getComfyUIPath());
        }
        voice.pauseWake();
        overlay.setDocked(false);
        overlay.setExpanded(true);
        overlay.setBubbleOpen(true);
        boolean german = PixelListenResult.germanUi();
        if (!voice.whisperPrepared() && !confirmWhisperDownload(german)) {
            listening = false;
            String declined = german
                    ? "Ohne Download bleibt die lokale Spracherkennung aus. Du kannst weiter tippen."
                    : "Without the download, local speech recognition stays off. You can still type.";
            panel.presentSpeech("Pixel", declined);
            voice.speak(declined, this::resumeWake);
            return;
        }
        voice.setAllowDownload(true);
        if (!voice.whisperPrepared()) {
            if (targets != null) {
                targets.openDashboard();
            }
            panel.presentSpeech(german ? "Einen Moment" : "One moment",
                    german ? "Ich richte die lokale Spracherkennung ein. Der Fortschritt steht in der Dashboard-Konsole."
                            : "I am setting up local speech recognition. Progress is shown in the dashboard console.");
            overlay.motion().waveOnce();
            voice.prepareWhisper(ready -> {
                if (!listening) {
                    return;
                }
                if (!ready) {
                    listening = false;
                    voice.setAllowDownload(false);
                    String failed = german
                            ? "Whisper konnte nicht eingerichtet werden. Die Details stehen in der Dashboard-Konsole."
                            : "Whisper could not be set up. Details are in the dashboard console.";
                    panel.presentSpeech("Pixel", failed);
                    voice.speak(failed, this::resumeWake);
                    return;
                }
                listenAfterSetup(german);
            });
            return;
        }
        listenAfterSetup(german);
    }

    private void listenAfterSetup(boolean german) {
        panel.presentSpeech(german ? "Ich höre zu" : "Listening",
                german ? "Sprich jetzt." : "Go ahead — I'm listening.");
        overlay.motion().waveOnce();
        voice.listenResult(10, result -> {
            voice.setAllowDownload(false);
            answerHeard(result);
            if (enabled() && voice.whisperPrepared()) {
                voice.startWake(this::onWake);
            }
        });
    }

    private boolean confirmWhisperDownload(boolean german) {
        if (PixelWhisperConsent.accepted()) {
            return true;
        }
        String message = german
                ? "Pixel kann lokal mit Whisper zuhören. Dafür werden einmalig Python-Pakete und das Sprachmodell geladen (etwa 500 MB). ComfyUI bleibt unverändert. Jetzt herunterladen?"
                : "Pixel can listen locally with Whisper. This downloads Python packages and the speech model once (about 500 MB). ComfyUI stays unchanged. Download now?";
        int choice = javax.swing.JOptionPane.showConfirmDialog(
                javax.swing.SwingUtilities.getWindowAncestor(overlay),
                message,
                "Pixel",
                javax.swing.JOptionPane.YES_NO_OPTION);
        if (choice == javax.swing.JOptionPane.YES_OPTION) {
            PixelWhisperConsent.remember(PixelWhisperConsent.Choice.ACCEPTED);
            return true;
        }
        PixelWhisperConsent.remember(PixelWhisperConsent.Choice.DECLINED);
        return false;
    }

    private void answerHeard(PixelListenResult result) {
        if (result == null || !result.ok()) {
            listening = false;
            overlay.setExpanded(true);
            overlay.setBubbleOpen(true);
            String message = result == null
                    ? PixelListenResult.failed("", "").userMessage()
                    : result.userMessage();
            panel.presentSpeech("Pixel", message);
            voice.speak(message, this::resumeWake);
            return;
        }
        answer(result.text());
    }

    private void answer(String heard) {
        listening = false;
        overlay.setExpanded(true);
        overlay.setBubbleOpen(true);
        PixelTurn turn = conversation.turn(heard, ranked, languageModel, !rendering, latest);
        panel.presentSpeech("Pixel", turn.spoken());
        if (turn.action() != CompanionAction.NONE) {
            router.run(turn, targets);
        }
        voice.speak(turn.spoken(), this::resumeWake);
    }

    private void onWake(String heard) {
        if (!enabled() || listening) {
            return;
        }
        String rest = PixelWake.commandAfter(heard);
        if (rest == null) {
            return;
        }
        voice.pauseWake();
        if (rest.isBlank()) {
            talk();
        } else {
            answer(rest);
        }
    }

    private void resumeWake() {
        if (enabled() && !listening) {
            voice.resumeWake();
        }
    }

    private void showAll() {
        java.awt.Window window = javax.swing.SwingUtilities.getWindowAncestor(overlay);
        Frame frame = window instanceof Frame owner ? owner : null;
        CompanionSuggestionListDialog dialog = new CompanionSuggestionListDialog(frame, ranked, hint -> {
            learning.accept(hint.hint().id());
            persistLearning();
            router.run(hint.hint().action(), targets);
        }, hint -> {
            learning.dismiss(hint.hint().id());
            persistLearning();
            snooze.snooze(hint.hint().id(), System.currentTimeMillis() + SNOOZE_MS);
            persistSnooze();
            publish();
        });
        dialog.setVisible(true);
    }

    private boolean gitAvailable() {
        long now = System.currentTimeMillis();
        if (now - gitCheckedAt < TimeUnit.MINUTES.toMillis(10)) {
            return gitAvailable;
        }
        gitCheckedAt = now;
        try {
            Process process = new ProcessBuilder("git", "--version").redirectErrorStream(true).start();
            if (!process.waitFor(2, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                gitAvailable = false;
            } else {
                gitAvailable = process.exitValue() == 0;
            }
        } catch (Exception ex) {
            gitAvailable = false;
        }
        return gitAvailable;
    }

    private void place(boolean left) {
        Container parent = panel.getParent();
        if (parent == null || !(parent.getLayout() instanceof BorderLayout)) {
            return;
        }
        parent.remove(panel);
        parent.add(panel, left ? BorderLayout.WEST : BorderLayout.EAST);
        revalidateParent();
    }

    private void revalidateParent() {
        Container parent = panel.getParent();
        if (parent != null) {
            parent.revalidate();
            parent.repaint();
        }
    }

    private boolean enabled() {
        return configService == null || configService.isAnimeCompanionEnabled();
    }

    private boolean minimal() {
        return configService != null && configService.isAnimeCompanionMinimal();
    }

    private int scale() {
        return configService == null ? 100 : configService.getAnimeCompanionScalePercent();
    }

    private int bubbleWidth() {
        return configService == null ? 360 : configService.getAnimeCompanionBubbleWidth();
    }

    private void saveBubbleWidth(int width) {
        if (configService != null) {
            configService.setAnimeCompanionBubbleWidth(width);
        }
    }

    private boolean left() {
        return configService != null && "WEST".equalsIgnoreCase(configService.getAnimeCompanionSide());
    }

    private boolean animations() {
        return configService == null || configService.isAnimeCompanionAnimations();
    }

    private boolean reduceMotion() {
        return configService != null && configService.isAnimeCompanionReduceMotion();
    }

    private boolean walkAlongBottom() {
        return configService == null || configService.isAnimeCompanionWalkAlongBottom();
    }

    private void saveMinimal(boolean minimal) {
        if (configService != null) {
            configService.setAnimeCompanionMinimal(minimal);
        }
    }

    private void saveScale(int percent) {
        if (configService != null) {
            configService.setAnimeCompanionScalePercent(percent);
        }
    }

    private void saveSide(boolean left) {
        if (configService != null) {
            configService.setAnimeCompanionSide(left ? "WEST" : "EAST");
        }
    }

    private void loadSnooze() {
        if (configService == null) {
            return;
        }
        try {
            JSONObject json = new JSONObject(configService.getAnimeCompanionSnoozeJson());
            java.util.Map<String, Long> stored = new java.util.HashMap<>();
            for (String key : json.keySet()) {
                stored.put(key, json.optLong(key));
            }
            snooze.replace(stored);
        } catch (RuntimeException ex) {
            logger.debug("Companion snooze reset: {}", ex.getMessage());
        }
    }

    private void persistSnooze() {
        if (configService == null) {
            return;
        }
        snooze.dropExpired(System.currentTimeMillis());
        configService.setAnimeCompanionSnoozeJson(new JSONObject(snooze.snapshot()).toString());
    }

    private void loadLearning() {
        if (configService == null) {
            return;
        }
        try {
            JSONObject json = new JSONObject(configService.getAnimeCompanionLearningJson());
            java.util.Map<String, Integer> dismissed = new java.util.HashMap<>();
            JSONObject counts = json.optJSONObject("dismissed");
            if (counts != null) {
                for (String key : counts.keySet()) {
                    dismissed.put(key, counts.optInt(key));
                }
            }
            java.util.Set<String> accepted = new java.util.HashSet<>();
            org.json.JSONArray array = json.optJSONArray("accepted");
            if (array != null) {
                for (int i = 0; i < array.length(); i++) {
                    accepted.add(array.optString(i));
                }
            }
            learning.load(dismissed, accepted);
        } catch (RuntimeException ex) {
            logger.debug("Companion learning reset: {}", ex.getMessage());
        }
    }

    private void persistLearning() {
        if (configService == null) {
            return;
        }
        JSONObject json = new JSONObject();
        json.put("dismissed", new JSONObject(learning.dismissedCounts()));
        json.put("accepted", new org.json.JSONArray(learning.acceptedIds()));
        configService.setAnimeCompanionLearningJson(json.toString());
    }
}
