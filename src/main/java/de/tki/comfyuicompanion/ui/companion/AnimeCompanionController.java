package de.tki.comfyuicompanion.ui.companion;

import de.tki.comfyuicompanion.service.companion.AnimeCompanionAdvisor;
import de.tki.comfyuicompanion.service.companion.AnimeCompanionImprover;
import de.tki.comfyuicompanion.service.companion.CompanionAction;
import de.tki.comfyuicompanion.service.companion.CompanionActionRouter;
import de.tki.comfyuicompanion.service.companion.CompanionEnvironmentProbe;
import de.tki.comfyuicompanion.service.companion.CompanionHint;
import de.tki.comfyuicompanion.service.companion.CompanionLanguageModel;
import de.tki.comfyuicompanion.service.companion.CompanionSnapshot;
import de.tki.comfyuicompanion.service.companion.CompanionSnoozeStore;
import de.tki.comfyuicompanion.service.companion.LocalCompanionLlm;
import de.tki.comfyuicompanion.service.impl.ConfigService;
import de.tki.comfyuicompanion.service.impl.LocalGemmaService;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Container;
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
    private volatile CompanionSnapshot latest = CompanionSnapshot.ready();
    private volatile CompanionHint suggestion;
    private volatile List<CompanionHint> setupHints = List.of();
    private volatile boolean checked;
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
        this.panel = new AnimeCompanionPanel(new AnimeCompanionPanel.Listener() {
            @Override
            public void onAction(CompanionAction action) {
                router.run(action, targets);
            }

            @Override
            public void onSnooze(String hintId) {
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
                place(left);
            }
        });
        loadSnooze();
    }

    public AnimeCompanionPanel panel() {
        return panel;
    }

    public void install(JFrame frame) {
        if (frame == null) {
            return;
        }
        Container content = frame.getContentPane();
        if (!(content.getLayout() instanceof BorderLayout)) {
            return;
        }
        panel.applyPreferences(minimal(), scale(), left());
        content.add(panel, left() ? BorderLayout.WEST : BorderLayout.EAST);
        panel.setVisible(enabled());
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                stop();
            }
        });
        scheduler.schedule(this::refreshChecks, 2, TimeUnit.SECONDS);
        scheduler.scheduleAtFixedRate(this::refreshChecks, 3, 3, TimeUnit.MINUTES);
        scheduler.scheduleAtFixedRate(this::refreshSuggestion, 6, 8, TimeUnit.MINUTES);
    }

    private java.util.function.Consumer<Boolean> visibilityListener;

    public void setVisibilityListener(java.util.function.Consumer<Boolean> visibilityListener) {
        this.visibilityListener = visibilityListener;
    }

    public void setEnabled(boolean enabled) {
        if (configService != null) {
            configService.setAnimeCompanionEnabled(enabled);
        }
        panel.setVisible(enabled);
        revalidateParent();
        if (visibilityListener != null) {
            visibilityListener.accept(enabled);
        }
    }

    public void refreshTheme() {
        panel.refreshTheme();
    }

    public void stop() {
        scheduler.shutdownNow();
        panel.setAnimationRunning(false);
    }

    void refreshChecks() {
        if (!busy.compareAndSet(false, true)) {
            return;
        }
        try {
            latest = probe.inspect(configService, gitAvailable());
            checked = true;
            setupHints = advisor.evaluate(latest, snooze, System.currentTimeMillis());
            SwingUtilities.invokeLater(this::publish);
        } catch (RuntimeException ex) {
            logger.debug("Companion check skipped: {}", ex.getMessage());
        } finally {
            busy.set(false);
        }
    }

    void refreshSuggestion() {
        if (!checked || !busy.compareAndSet(false, true)) {
            return;
        }
        try {
            suggestion = improver.suggest(latest, languageModel);
            SwingUtilities.invokeLater(this::publish);
        } catch (RuntimeException ex) {
            logger.debug("Companion suggestion skipped: {}", ex.getMessage());
        } finally {
            busy.set(false);
        }
    }

    private void publish() {
        if (!panel.isVisible()) {
            return;
        }
        long now = System.currentTimeMillis();
        List<CompanionHint> hints = setupHints.stream()
                .filter(hint -> !snooze.isSnoozed(hint.id(), now))
                .toList();
        if (!hints.isEmpty()) {
            panel.present(hints.get(0), hints.size() - 1);
            return;
        }
        if (suggestion != null && !snooze.isSnoozed(suggestion.id(), now)) {
            panel.present(suggestion, 0);
            return;
        }
        panel.presentIdle();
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

    private boolean left() {
        return configService != null && "WEST".equalsIgnoreCase(configService.getAnimeCompanionSide());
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
}
