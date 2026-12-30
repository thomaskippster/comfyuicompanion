package de.tki.comfyuicompanion.ui.companion;

import de.tki.comfyuicompanion.Main;
import de.tki.comfyuicompanion.service.companion.CompanionAction;
import de.tki.comfyuicompanion.service.companion.CompanionHint;
import de.tki.comfyuicompanion.service.companion.CompanionMood;
import de.tki.comfyuicompanion.service.companion.RankedHint;
import de.tki.comfyuicompanion.service.impl.ConfigService;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import javax.imageio.ImageIO;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnimeCompanionAppShotTest {

    @Test
    void miraSitsOnTheRealWindowWithoutCoveringTheTabs() throws Exception {
        Path dir = Path.of("target", "companion-preview");
        Files.createDirectories(dir);
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(Main.AppConfig.class)) {
            Main frame = context.getBean(Main.class);
            ConfigService config = context.getBean(ConfigService.class);
            config.setBlueprintGalleryEnabled(true);
            config.setPromptLabEnabled(true);
            config.setVideoArchitectEnabled(true);
            config.setDarkMode(true);
            config.setAnimeCompanionEnabled(true);
            SwingUtilities.invokeAndWait(() -> frame.launch(new String[]{}));
            Thread.sleep(800);
            SwingUtilities.invokeAndWait(() -> {
                frame.setSize(1440, 920);
                frame.updateTabVisibility();
                frame.setupTheme(true);
            });
            MiraOverlay overlay = (MiraOverlay) frame.getGlassPane();
            assertTrue(overlay.isVisible());
            overlay.bubble().present(sample(CompanionMood.WARNING, "ComfyUI antwortet nicht",
                    "Die Installation ist da, aber 127.0.0.1:8188 antwortet gerade nicht."), 3);
            SwingUtilities.invokeAndWait(() -> {
                overlay.tick();
                overlay.bubble().revealTick(true);
                overlay.layoutParts();
                frame.validate();
            });
            JTabbedPane tabs = findTabs(frame);
            assertNotNull(tabs);
            assertTrue(tabs.getWidth() > 1100, "tabs stayed wide, width=" + tabs.getWidth());
            assertFalse(overlay.contains(tabs.getWidth() / 2, 120), "center of the window stays clickable");
            select(frame, tabs, "Dashboard");
            write(frame, dir.resolve("app-dark-dashboard.png"));
            select(frame, tabs, "Settings");
            write(frame, dir.resolve("app-dark-settings.png"));
            SwingUtilities.invokeAndWait(() -> saveList(frame, dir.resolve("suggestions-dark.png"), true));
            SwingUtilities.invokeAndWait(() -> {
                config.setDarkMode(false);
                frame.setupTheme(false);
                overlay.bubble().present(sample(CompanionMood.HAPPY, "16-GB-Profil passt",
                        "FastWan, RealESRGAN x2 und RIFE passen auf diese Karte."), 1);
                overlay.tick();
                overlay.bubble().revealTick(true);
            });
            select(frame, tabs, "Image Lab");
            write(frame, dir.resolve("app-light-image-lab.png"));
            select(frame, tabs, "Video Architect (Beta)");
            write(frame, dir.resolve("app-light-video.png"));
            SwingUtilities.invokeAndWait(() -> saveList(frame, dir.resolve("suggestions-light.png"), false));

            Path frames = dir.resolve("motion");
            Files.createDirectories(frames);
            for (int i = 0; i < 24; i++) {
                int index = i;
                SwingUtilities.invokeAndWait(() -> {
                    overlay.setWindowActive(true);
                    if (index == 0) {
                        overlay.bubble().presentIdle();
                    }
                    if (index == 16) {
                        overlay.bubble().present(sample(CompanionMood.HAPPY, "16-GB-Profil passt",
                                "FastWan, RealESRGAN und RIFE passen auf diese Karte."), 0);
                        overlay.bubble().revealTick(true);
                    }
                    for (int step = 0; step < 12; step++) {
                        overlay.tick();
                    }
                });
                write(frame, frames.resolve(String.format("frame-%02d.png", index)));
            }
            frame.dispose();
        }
        assertTrue(Files.size(dir.resolve("app-dark-dashboard.png")) > 20_000);
        assertTrue(Files.size(dir.resolve("app-light-image-lab.png")) > 20_000);
    }

    private static void saveList(Main frame, Path file, boolean dark) {
        try {
            if (dark) {
                frame.setupTheme(true);
            }
            var hints = java.util.List.of(
                    new RankedHint(sample(CompanionMood.WARNING, "ComfyUI fehlt noch",
                            "Ich finde keine Installation mit main.py."), 625, "Blocker"),
                    new RankedHint(sample(CompanionMood.THINKING, "Profil unter 12 GB",
                            "Mit 8 GB passt FastWan nicht."), 500, "Hardware"),
                    new RankedHint(sample(CompanionMood.HAPPY, "Snapshot fehlt",
                            "Vor dem nächsten Node-Update einen Snapshot nehmen."), 96, "Nodes"));
            var dialog = new CompanionSuggestionListDialog(frame, hints, hint -> { }, hint -> { });
            dialog.setVisible(true);
            BufferedImage image = new BufferedImage(Math.max(1, dialog.getWidth()), Math.max(1, dialog.getHeight()), BufferedImage.TYPE_INT_RGB);
            dialog.paint(image.getGraphics());
            ImageIO.write(image, "png", file.toFile());
            dialog.dispose();
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    private static CompanionHint sample(CompanionMood mood, String title, String message) {
        return new CompanionHint("shot", mood, title, message, "Ansehen", CompanionAction.OPEN_SETTINGS, false);
    }

    private static void select(Main frame, JTabbedPane tabs, String title) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (int i = 0; i < tabs.getTabCount(); i++) {
                if (title.equals(tabs.getTitleAt(i))) {
                    tabs.setSelectedIndex(i);
                    return;
                }
            }
        });
        Thread.sleep(200);
    }

    private static void write(Main frame, Path file) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                BufferedImage image = new BufferedImage(frame.getWidth(), frame.getHeight(), BufferedImage.TYPE_INT_RGB);
                frame.paint(image.getGraphics());
                ImageIO.write(image, "png", file.toFile());
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        });
    }

    private static JTabbedPane findTabs(Component root) {
        List<Component> all = new ArrayList<>();
        collect(root, all);
        return (JTabbedPane) all.stream().filter(c -> c instanceof JTabbedPane).findFirst().orElse(null);
    }

    private static void collect(Component component, List<Component> all) {
        all.add(component);
        if (component instanceof java.awt.Container container) {
            for (Component child : container.getComponents()) {
                collect(child, all);
            }
        }
    }
}
