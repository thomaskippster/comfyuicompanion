package de.tki.comfyuicompanion.ui.panel;

import de.tki.comfyuicompanion.ui.GradientButton;
import de.tki.comfyuicompanion.ui.UiKit;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DashboardActionWrapTest {

    @Test
    void narrowOverviewKeepsActionLabelsWholeAndPromptLinesIntact() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                MainDashboardPanel.WrappingButtonRow row = new MainDashboardPanel.WrappingButtonRow();
                row.add(action("Launch", true));
                row.add(action("Restart", false));
                row.add(action("Stop", false));
                row.add(action("Browser", false));
                row.add(action("Setup", false));
                row.setSize(420, 160);
                row.doLayout();
                for (java.awt.Component child : row.getComponents()) {
                    JButton button = (JButton) child;
                    FontMetrics metrics = button.getFontMetrics(button.getFont());
                    assertTrue(button.getWidth() >= metrics.stringWidth(button.getText()) + 16,
                            button.getText());
                }

                JTextArea story = new JTextArea(
                        "A rocket launch from a launch pad in the desert. People watching the launch from a train station.");
                story.setFont(new Font("SansSerif", Font.PLAIN, 13));
                story.setForeground(new Color(232, 232, 238));
                story.setBackground(new Color(22, 24, 36));
                story.setOpaque(true);
                JScrollPane scroll = UiKit.wrapWrappingText(story, 4);
                int line = story.getFontMetrics(story.getFont()).getHeight();
                int expected = 4 * line + story.getMargin().top + story.getMargin().bottom + 2;
                assertEquals(expected, scroll.getPreferredSize().height);
                assertEquals(18, story.getMargin().right);
                story.setSize(420, scroll.getPreferredSize().height);

                JPanel labels = new JPanel(new BorderLayout(0, 8));
                labels.setOpaque(false);
                JLabel title = new JLabel("Positive Prompt");
                title.setForeground(Color.WHITE);
                title.setFont(new Font("SansSerif", Font.PLAIN, 13));
                JLabel model = new JLabel("AI Model    Gemma-3-4B (~3.3 GB - Balanced (Default))");
                model.setForeground(new Color(210, 210, 220));
                model.setFont(new Font("SansSerif", Font.PLAIN, 13));
                labels.add(title, BorderLayout.NORTH);
                labels.add(model, BorderLayout.SOUTH);
                Dimension labelsSize = labels.getPreferredSize();
                labels.setSize(Math.max(420, labelsSize.width + 8), labelsSize.height + 8);
                labels.doLayout();

                Path dir = Path.of("target", "companion-preview");
                Files.createDirectories(dir);
                write(row, dir.resolve("dashboard-actions.png"), new Color(16, 18, 28));
                write(labels, dir.resolve("prompt-labels.png"), new Color(22, 24, 36));
                write(story, dir.resolve("prompt-lines.png"), new Color(22, 24, 36));
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        });
    }

    private static JButton action(String text, boolean accent) {
        JButton button = accent ? new GradientButton(text) : new JButton(text);
        button.setFont(new Font("SansSerif", Font.BOLD, 13));
        button.setIconTextGap(6);
        return button;
    }

    private static void write(JComponent panel, Path file, Color background) throws Exception {
        BufferedImage image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(background);
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        panel.paint(g);
        g.dispose();
        ImageIO.write(image, "png", file.toFile());
    }
}
