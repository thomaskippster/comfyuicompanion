package de.tki.comfyuicompanion.ui.companion;

import de.tki.comfyuicompanion.service.companion.CompanionMood;
import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;

import javax.swing.JComponent;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

/**
 * Draws one full-body pose with a light squash and stretch. A simple puppet is the fallback.
 */
public class MiraSpriteView extends JComponent {

    private final MiraSprites sprites = new MiraSprites(this::framesReady);
    private final MiraMotion motion;
    private CompanionMood mood = CompanionMood.IDLE;

    public MiraSpriteView(MiraMotion motion) {
        this.motion = motion;
        setOpaque(false);
    }

    private void framesReady() {
        javax.swing.SwingUtilities.invokeLater(this::repaint);
    }

    public void setMood(CompanionMood mood) {
        this.mood = mood == null ? CompanionMood.IDLE : mood;
    }

    int appearanceToken() {
        int stride = (int) Math.round(motion.stridePhase() * 8);
        return frameFor(motion).ordinal() * 128 + (stride & 127);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double sx = motion.squashX();
        double sy = motion.squashY();
        int cx = getWidth() / 2;
        int feet = getHeight() - 4;
        AffineTransform transform = g2.getTransform();
        g2.translate(cx, feet);
        g2.scale(sx, sy);
        g2.translate(-cx, -feet);
        if (motion.pose() == MiraMotion.Pose.WALK && sprites.hasFrames()) {
            paintStride(g2);
        } else {
            BufferedImage image = sprites.image(frameFor(motion));
            if (image != null) {
                drawFitted(g2, image, 1f);
            } else {
                paintPuppet(g2);
            }
        }
        g2.setTransform(transform);
        g2.dispose();
    }

    private MiraSprites.Frame frameFor(MiraMotion motion) {
        return switch (motion.pose()) {
            case WALK -> walkFrame(motion.stridePhase());
            case HOP -> MiraSprites.Frame.HOP;
            case JUMP -> MiraSprites.Frame.JUMP;
            case WAVE -> MiraSprites.Frame.WAVE;
            case TALK -> motion.mouthOpen() ? MiraSprites.Frame.TALK : restingFace();
            case IDLE -> restingFace();
        };
    }

    private MiraSprites.Frame restingFace() {
        if (motion.blinking()) {
            return MiraSprites.Frame.BLINK;
        }
        if (motion.flickering()) {
            return MiraSprites.Frame.FLICKER;
        }
        if (mood == CompanionMood.THINKING) {
            return MiraSprites.Frame.THINK;
        }
        return MiraSprites.Frame.IDLE;
    }

    private static final MiraSprites.Frame[] STRIDE = {
            MiraSprites.Frame.WALK_A,
            MiraSprites.Frame.WALK_C,
            MiraSprites.Frame.WALK_B,
            MiraSprites.Frame.WALK_C
    };

    private void paintStride(Graphics2D g2) {
        double phase = motion.stridePhase();
        double scaled = phase % STRIDE.length;
        if (scaled < 0) {
            scaled += STRIDE.length;
        }
        int index = (int) Math.round(scaled) % STRIDE.length;
        BufferedImage frame = sprites.image(STRIDE[index]);
        if (frame == null) {
            paintPuppet(g2);
            return;
        }
        drawFitted(g2, frame, 1f);
    }

    private void drawFitted(Graphics2D g2, BufferedImage image, float alpha) {
        int w = getWidth() - 8;
        int h = (int) Math.round(w * (image.getHeight() / (double) image.getWidth()));
        if (h > getHeight() - 4) {
            h = getHeight() - 4;
            w = (int) Math.round(h * (image.getWidth() / (double) image.getHeight()));
        }
        int x = (getWidth() - w) / 2;
        int y = getHeight() - h - 2;
        var previous = g2.getComposite();
        if (alpha < 0.99f) {
            g2.setComposite(AlphaComposite.SrcOver.derive(alpha));
        }
        g2.drawImage(image, x, y, w, h, null);
        g2.setComposite(previous);
    }

    private static MiraSprites.Frame walkFrame(double position) {
        int step = (int) Math.floor(Math.abs(position)) % STRIDE.length;
        return STRIDE[step];
    }

    private void paintPuppet(Graphics2D g2) {
        int cx = getWidth() / 2;
        int feet = getHeight() - 8;
        int hip = feet - getHeight() / 3;
        g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(new Color(0x3A3F46));
        double step = Math.sin(motion.walkPosition() * Math.PI * 2);
        g2.drawLine(cx - 16, hip, cx - 18 + (int) (step * 8), feet);
        g2.drawLine(cx + 16, hip, cx + 18 - (int) (step * 8), feet);
        g2.setColor(new Color(0xE4D7C3));
        int head = hip - getHeight() / 3;
        g2.fillRoundRect(cx - 46, head, 92, 78, 16, 16);
        g2.setColor(new Color(0x10140F));
        g2.fillRoundRect(cx - 34, head + 12, 68, 46, 8, 8);
        g2.setColor(new Color(0x3DDC97));
        if (!motion.blinking()) {
            g2.fillRect(cx - 16, head + 26, 8, 8);
            g2.fillRect(cx + 8, head + 26, 8, 8);
        } else {
            g2.fillRect(cx - 16, head + 29, 8, 2);
            g2.fillRect(cx + 8, head + 29, 8, 2);
        }
        g2.setColor(CreativeStudioPalette.STATUS_OK);
        g2.fillOval(cx + 28, head + 64, 6, 6);
    }
}
