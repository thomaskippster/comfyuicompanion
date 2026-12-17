package de.tki.comfyuicompanion.ui.companion;

import javax.swing.JComponent;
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

    private final MiraSprites sprites = new MiraSprites();
    private final MiraMotion motion;

    public MiraSpriteView(MiraMotion motion) {
        this.motion = motion;
        setOpaque(false);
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
        BufferedImage image = sprites.image(frameFor(motion));
        if (image != null) {
            int w = getWidth() - 8;
            int h = (int) Math.round(w * (image.getHeight() / (double) image.getWidth()));
            if (h > getHeight() - 4) {
                h = getHeight() - 4;
                w = (int) Math.round(h * (image.getWidth() / (double) image.getHeight()));
            }
            int x = (getWidth() - w) / 2;
            int y = getHeight() - h - 2;
            g2.drawImage(image, x, y, w, h, null);
            if (motion.blinking()) {
                g2.setColor(new Color(40, 24, 56, 180));
                g2.setStroke(new BasicStroke(Math.max(2f, w / 40f)));
                int eyeY = y + (int) (h * 0.16);
                g2.drawLine(x + w / 3, eyeY, x + w / 3 + w / 14, eyeY);
                g2.drawLine(x + w / 2, eyeY, x + w / 2 + w / 14, eyeY);
            }
        } else {
            paintPuppet(g2);
        }
        g2.setTransform(transform);
        g2.dispose();
    }

    private MiraSprites.Frame frameFor(MiraMotion motion) {
        return switch (motion.pose()) {
            case WALK -> ((int) (motion.walkPosition() * 4) % 2 == 0) ? MiraSprites.Frame.WALK_A : MiraSprites.Frame.WALK_B;
            case HOP -> MiraSprites.Frame.HOP;
            case JUMP -> MiraSprites.Frame.JUMP;
            case WAVE -> MiraSprites.Frame.WAVE;
            case TALK -> motion.mouthOpen() ? MiraSprites.Frame.TALK : MiraSprites.Frame.IDLE;
            case IDLE -> MiraSprites.Frame.IDLE;
        };
    }

    private void paintPuppet(Graphics2D g2) {
        int cx = getWidth() / 2;
        int feet = getHeight() - 8;
        int hip = feet - getHeight() / 3;
        int shoulder = hip - getHeight() / 5;
        g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(new Color(0x3A2C55));
        double step = Math.sin(motion.walkPosition() * Math.PI * 2);
        g2.drawLine(cx, hip, cx - 14 + (int) (step * 10), feet);
        g2.drawLine(cx, hip, cx + 14 - (int) (step * 10), feet);
        g2.setColor(new Color(0xC4B5FD));
        g2.fillRoundRect(cx - 28, shoulder - 10, 56, hip - shoulder + 16, 18, 18);
        g2.setColor(new Color(0xF6E7D4));
        g2.fillOval(cx - 22, shoulder - 58, 44, 48);
        double ear = motion.pose() == MiraMotion.Pose.TALK ? Math.sin(motion.mouthOpen() ? 0.4 : 0) : 0;
        g2.setColor(new Color(0xF6E7D4));
        g2.fillOval(cx - 18, shoulder - 92 - (int) (ear * 6), 12, 36);
        g2.fillOval(cx + 6, shoulder - 92 - (int) (ear * 6), 12, 36);
        g2.setColor(new Color(0x6D28D9));
        g2.fillOval(cx - 15, shoulder - 84 - (int) (ear * 6), 6, 20);
        g2.fillOval(cx + 9, shoulder - 84 - (int) (ear * 6), 6, 20);
        g2.setColor(new Color(0x14B8A6));
        g2.fillOval(cx - 4, shoulder - 62, 8, 8);
    }
}
