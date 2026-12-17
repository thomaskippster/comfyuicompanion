package de.tki.comfyuicompanion.ui.companion;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

/**
 * Click-through layer. Only Pixel and the speech bubble receive the pointer.
 */
public class MiraOverlay extends JComponent {

    private final MiraMotion motion = new MiraMotion();
    private final MiraSpriteView sprite = new MiraSpriteView(motion);
    private final AnimeCompanionPanel bubble;
    private final Timer timer;
    private final Rectangle spriteBounds = new Rectangle();
    private final Rectangle bubbleBounds = new Rectangle();
    private boolean reduceMotion;
    private boolean animations = true;
    private boolean paused;
    private boolean windowActive = true;
    private boolean walkAlongBottom = true;
    private boolean onLeft;
    private boolean minimal;
    private String lastHintId = "";
    private int lastAppearance = -1;

    public MiraOverlay(AnimeCompanionPanel bubble) {
        this.bubble = bubble;
        setOpaque(false);
        setLayout(null);
        bubble.useOverlayChrome();
        add(sprite);
        add(bubble);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                layoutParts();
            }
        });
        timer = new Timer(33, event -> tick());
        timer.setRepeats(true);
    }

    public AnimeCompanionPanel bubble() {
        return bubble;
    }

    public MiraMotion motion() {
        return motion;
    }

    public void setReduceMotion(boolean reduceMotion) {
        this.reduceMotion = reduceMotion;
    }

    public void setAnimations(boolean animations) {
        this.animations = animations;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    public void setWindowActive(boolean windowActive) {
        this.windowActive = windowActive;
    }

    public void setWalkAlongBottom(boolean walkAlongBottom) {
        this.walkAlongBottom = walkAlongBottom;
    }

    public void setOnLeft(boolean onLeft) {
        this.onLeft = onLeft;
    }

    public void setMinimal(boolean minimal) {
        this.minimal = minimal;
        layoutParts();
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

    public void tick() {
        if (!isShowing()) {
            return;
        }
        boolean freeze = paused || !windowActive || !animations;
        if (freeze && !bubble.isTalking()) {
            return;
        }
        Rectangle previous = new Rectangle(spriteBounds);
        Rectangle previousBubble = new Rectangle(bubbleBounds);
        boolean talking = bubble.isTalking() && animations && !reduceMotion && !freeze;
        if (talking) {
            String id = bubble.currentHint() == null ? "" : bubble.currentHint().id();
            if (!id.equals(lastHintId)) {
                motion.waveOnce();
                lastHintId = id;
            }
        }
        motion.tick(reduceMotion, talking, freeze);
        noticePointer();
        var hint = bubble.currentHint();
        sprite.setMood(hint == null ? de.tki.comfyuicompanion.service.companion.CompanionMood.IDLE : hint.mood());
        boolean textAdvanced = bubble.revealTick(reduceMotion || freeze || !animations);
        layoutParts();
        boolean spriteMoved = !previous.equals(spriteBounds);
        boolean bubbleMoved = !previousBubble.equals(bubbleBounds);
        if (spriteMoved) {
            repaint(previous);
            repaint(spriteBounds);
        }
        if (bubbleMoved) {
            repaint(previousBubble);
            repaint(bubbleBounds);
        }
        int appearance = sprite.appearanceToken();
        if (spriteMoved || appearance != lastAppearance) {
            sprite.repaint();
            lastAppearance = appearance;
        }
        if (bubbleMoved || textAdvanced) {
            bubble.repaint();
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

    @Override
    public void doLayout() {
        layoutParts();
    }

    public void layoutParts() {
        int width = getWidth();
        int height = getHeight();
        if (width < 80 || height < 80) {
            return;
        }
        int cap = Math.max(110, (int) (width * (minimal ? 0.12 : 0.18)));
        int spriteW = Math.min(minimal ? 120 : 168, cap);
        int spriteH = Math.min(height - 24, spriteW * 2);
        int margin = 10;
        int travel = walkAlongBottom ? Math.max(0, (int) (width * 0.42) - spriteW) : 0;
        int along = (int) (travel * (1.0 - motion.walkPosition()));
        int x = onLeft ? margin + (walkAlongBottom ? (int) (motion.walkPosition() * travel) : 0)
                : width - spriteW - margin - along;
        x += motion.leanPixels();
        int lift = (int) (motion.lift() * Math.min(56, spriteH / 6.0));
        int y = height - spriteH - 8 - lift - motion.bobPixels();
        sprite.setBounds(x, y, spriteW, spriteH);
        spriteBounds.setBounds(sprite.getBounds());
        int bubbleW = Math.min(300, Math.max(220, (int) (width * 0.2)));
        int bubbleH = minimal ? 132 : 176;
        int bubbleX = onLeft ? Math.min(width - bubbleW - 8, x + spriteW / 3) : Math.max(8, x - bubbleW + 36);
        int bubbleY = Math.max(8, y + spriteH / 5);
        bubble.setBounds(bubbleX, bubbleY, bubbleW, bubbleH);
        bubbleBounds.setBounds(bubble.getBounds());
    }

    private void noticePointer() {
        if (!windowActive || paused) {
            return;
        }
        try {
            PointerInfo info = MouseInfo.getPointerInfo();
            if (info == null || spriteBounds.isEmpty()) {
                return;
            }
            Point pointer = new Point(info.getLocation());
            SwingUtilities.convertPointFromScreen(pointer, this);
            int centerX = spriteBounds.x + spriteBounds.width / 2;
            int centerY = spriteBounds.y + spriteBounds.height / 2;
            int dx = pointer.x - centerX;
            int dy = pointer.y - centerY;
            motion.noticeCursor(dx, dx * dx + dy * dy < 260 * 260);
        } catch (RuntimeException ignored) {
            // Headless test runs have no pointer.
        }
    }

    @Override
    public boolean contains(int x, int y) {
        return isVisible() && (spriteBounds.contains(x, y) || bubbleBounds.contains(x, y));
    }
}
