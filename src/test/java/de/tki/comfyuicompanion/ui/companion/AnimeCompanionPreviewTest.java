package de.tki.comfyuicompanion.ui.companion;

import de.tki.comfyuicompanion.service.companion.CompanionAction;
import de.tki.comfyuicompanion.service.companion.CompanionHint;
import de.tki.comfyuicompanion.service.companion.CompanionMood;
import de.tki.comfyuicompanion.ui.ThemeManager;
import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AnimeCompanionPreviewTest {

    @Test
    void rendersCompanionInDarkAndLight() throws Exception {
        Path dir = Path.of("target", "companion-preview");
        Files.createDirectories(dir);
        SwingUtilities.invokeAndWait(() -> {
            try {
                write(true, dir.resolve("companion-dark.png"));
                write(false, dir.resolve("companion-light.png"));
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        });
        assertTrue(Files.size(dir.resolve("companion-dark.png")) > 10_000);
        assertTrue(Files.size(dir.resolve("companion-light.png")) > 10_000);
    }

    private static void write(boolean dark, Path file) throws Exception {
        ThemeManager.applyTheme(dark);
        AnimeCompanionPanel companion = new AnimeCompanionPanel(null);
        companion.applyPreferences(false, 100, false);
        companion.refreshTheme();
        if (dark) {
            companion.present(new CompanionHint(
                    "comfy-unreachable",
                    CompanionMood.WARNING,
                    "ComfyUI antwortet nicht",
                    "Die Installation ist da, aber 127.0.0.1:8188 antwortet gerade nicht. Ein Start oder ein kurzer Scan klärt das.",
                    "Verbindung prüfen",
                    CompanionAction.SCAN_COMFY,
                    false), 2);
        } else {
            companion.present(new CompanionHint(
                    "improve-rules",
                    CompanionMood.HAPPY,
                    "Pixel schlägt vor",
                    "Für 16 GB VRAM lasse ich FastWan bei 832×480 starten, danach RealESRGAN x2 und RIFE.",
                    "",
                    CompanionAction.NONE,
                    true), 0);
        }
        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(CreativeStudioPalette.background(dark));
        JLabel headline = new JLabel(dark ? "Companion for ComfyUI" : "Companion for ComfyUI");
        headline.setForeground(CreativeStudioPalette.text(dark));
        headline.setFont(new Font("SansSerif", Font.BOLD, 28));
        headline.setBorder(javax.swing.BorderFactory.createEmptyBorder(28, 28, 28, 28));
        page.add(headline, BorderLayout.NORTH);
        page.add(companion, BorderLayout.EAST);

        JFrame frame = new JFrame();
        frame.setContentPane(page);
        frame.setSize(new Dimension(1100, 820));
        frame.validate();
        frame.setVisible(true);
        BufferedImage image = new BufferedImage(frame.getWidth(), frame.getHeight(), BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D graphics = image.createGraphics();
        frame.paint(graphics);
        graphics.dispose();
        ImageIO.write(image, "png", file.toFile());
        frame.dispose();
    }
}
