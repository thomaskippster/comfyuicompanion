package de.tki.comfyuicompanion.ui.companion;

import de.tki.comfyuicompanion.service.companion.CompanionMood;
import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;

/**
 * Mira portrait with a slow breath and an occasional blink. Frames live in
 * {@code /companion/mira-*.jpg}; a flat drawing stands in when a frame is missing.
 */
public class CompanionCharacterView extends JComponent {

    private final Map<CompanionMood, BufferedImage> frames = loadFrames();
    private final BufferedImage blink;
    private CompanionMood mood = CompanionMood.IDLE;
    private double phase = 0;
    private int blinkTicks = 0;
    private final Timer timer;

    public CompanionCharacterView() {
        blink = read("/companion/mira-blink.jpg");
        timer = new Timer(140, e -> tick());
        timer.setRepeats(true);
        setOpaque(false);
    }

    public void setMood(CompanionMood mood) {
        this.mood = mood == null ? CompanionMood.IDLE : mood;
        repaint();
    }

    public void setAnimationRunning(boolean running) {
        if (running) {
            if (!timer.isRunning()) {
                timer.start();
            }
        } else {
            timer.stop();
        }
    }

    @Override
    public void addNotify() {
        super.addNotify();
        setAnimationRunning(true);
    }

    @Override
    public void removeNotify() {
        setAnimationRunning(false);
        super.removeNotify();
    }

    private void tick() {
        phase += 0.22;
        if (blinkTicks > 0) {
            blinkTicks--;
        } else if ((mood == CompanionMood.IDLE || mood == CompanionMood.HAPPY) && Math.sin(phase) > 0.97) {
            blinkTicks = 2;
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int arc = 22;
        g2.setColor(new Color(0x141726));
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);

        BufferedImage image = blinkTicks > 0 && blink != null ? blink : frames.get(mood);
        if (image == null) {
            image = frames.get(CompanionMood.IDLE);
        }
        RoundRectangle2D clip = new RoundRectangle2D.Float(1, 1, getWidth() - 2f, getHeight() - 2f, arc, arc);
        g2.setClip(clip);
        if (image != null) {
            double breath = 1.0 + Math.sin(phase) * 0.012;
            int targetW = (int) Math.round(getWidth() * breath);
            int targetH = (int) Math.round(targetW * (image.getHeight() / (double) image.getWidth()));
            int x = (getWidth() - targetW) / 2;
            int y = Math.max(0, (getHeight() - targetH) / 2);
            g2.drawImage(image, x, y, targetW, targetH, null);
        } else {
            paintPlaceholder(g2);
        }
        g2.setClip(null);
        g2.setColor(new Color(168, 85, 247, 90));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, arc, arc);
        g2.dispose();
    }

    private void paintPlaceholder(Graphics2D g2) {
        int cx = getWidth() / 2;
        int cy = getHeight() / 2 - 10;
        g2.setColor(CreativeStudioPalette.ACCENT_PURPLE);
        g2.fill(new Ellipse2D.Double(cx - 46, cy - 58, 92, 78));
        g2.setColor(new Color(0xF3C7B0));
        g2.fill(new Ellipse2D.Double(cx - 32, cy - 40, 64, 70));
        g2.setColor(CreativeStudioPalette.DARK_TEAL);
        g2.fillOval(cx - 34, cy - 18, 14, 28);
        g2.setColor(new Color(0xC9C9D1));
        g2.fillRoundRect(cx - 28, cy + 28, 56, 16, 12, 12);
        g2.setColor(new Color(0xC4B5FD));
        g2.fillRoundRect(cx - 40, cy + 48, 80, 70, 24, 24);
    }

    private static Map<CompanionMood, BufferedImage> loadFrames() {
        Map<CompanionMood, BufferedImage> loaded = new EnumMap<>(CompanionMood.class);
        put(loaded, CompanionMood.IDLE, "/companion/mira-idle.jpg");
        put(loaded, CompanionMood.HAPPY, "/companion/mira-happy.jpg");
        put(loaded, CompanionMood.THINKING, "/companion/mira-thinking.jpg");
        put(loaded, CompanionMood.WARNING, "/companion/mira-warning.jpg");
        return loaded;
    }

    private static void put(Map<CompanionMood, BufferedImage> target, CompanionMood mood, String resource) {
        BufferedImage image = read(resource);
        if (image != null) {
            target.put(mood, image);
        }
    }

    private static BufferedImage read(String resource) {
        try (var in = CompanionCharacterView.class.getResourceAsStream(resource)) {
            if (in == null) {
                return null;
            }
            return ImageIO.read(in);
        } catch (IOException ex) {
            return null;
        }
    }
}
