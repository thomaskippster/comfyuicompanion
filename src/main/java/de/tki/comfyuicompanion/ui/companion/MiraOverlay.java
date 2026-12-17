package de.tki.comfyuicompanion.ui.companion;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JScrollBar;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTree;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.text.JTextComponent;
import java.awt.Component;
import java.awt.Container;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.awt.Rectangle;
import java.awt.Window;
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
    private boolean pointerLeftOfSprite;
    private boolean yielding;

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
        noticePointer();
        motion.tick(reduceMotion, talking, freeze);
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
        if (ownedDialogOpen()) {
            sprite.setVisible(false);
            bubble.setVisible(false);
            spriteBounds.setBounds(0, 0, 0, 0);
            bubbleBounds.setBounds(0, 0, 0, 0);
            return;
        }
        sprite.setVisible(true);
        bubble.setVisible(true);
        int margin = 10;
        int x = Math.max(margin, Math.min(width - spriteW - margin, homeX(width, spriteW) + motion.dodgePixels()));
        int lift = (int) (motion.lift() * Math.min(56, spriteH / 6.0));
        int y = Math.max(8, restingTop(height, spriteH) - lift - motion.bobPixels() - motion.dodgeYPixels());
        sprite.setBounds(x, y, spriteW, spriteH);
        spriteBounds.setBounds(sprite.getBounds());
        int bubbleW = Math.min(300, Math.max(220, (int) (width * 0.2)));
        int bubbleH = minimal ? 132 : 176;
        int bubbleX = bubbleX(width, x, spriteW, bubbleW);
        int bubbleY = Math.max(8, y + spriteH / 5);
        bubble.setBounds(bubbleX, bubbleY, bubbleW, bubbleH);
        bubbleBounds.setBounds(bubble.getBounds());
    }

    /** Feet stay above the footer line. */
    private int restingTop(int height, int spriteH) {
        return height - spriteH - 32;
    }

    private int homeX(int width, int spriteW) {
        int margin = 10;
        int travel = walkAlongBottom ? Math.max(0, (int) (width * 0.42) - spriteW) : 0;
        int along = (int) (travel * (1.0 - motion.walkPosition()));
        int x = onLeft ? margin + (walkAlongBottom ? (int) (motion.walkPosition() * travel) : 0)
                : width - spriteW - margin - along;
        return x + motion.leanPixels();
    }

    private int bubbleX(int width, int spriteX, int spriteW, int bubbleW) {
        if (onLeft && !motion.traveling()) {
            return Math.min(width - bubbleW - 8, spriteX + spriteW / 3);
        }
        if (motion.traveling() && pointerLeftOfSprite) {
            return Math.min(width - bubbleW - 8, spriteX + spriteW - 36);
        }
        if (onLeft) {
            return Math.min(width - bubbleW - 8, spriteX + spriteW / 3);
        }
        return Math.max(8, spriteX - bubbleW + 36);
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
            steer(pointer);
        } catch (RuntimeException ignored) {
            // Headless test runs have no pointer.
        }
    }

    /**
     * Slides Pixel off a button the pointer is trying to reach. The speech
     * bubble keeps its own hit target, so its buttons stay usable.
     */
    void steer(Point pointer) {
        if (ownedDialogOpen()) {
            return;
        }
        if (pointer == null || spriteBounds.isEmpty()) {
            parkOffControls(null);
            return;
        }
        int centerX = spriteBounds.x + spriteBounds.width / 2;
        int centerY = spriteBounds.y + spriteBounds.height / 2;
        int dx = pointer.x - centerX;
        int dy = pointer.y - centerY;
        motion.noticeCursor(dx, dx * dx + dy * dy < 260 * 260);
        if (bubbleBounds.contains(pointer)) {
            return;
        }
        Rectangle reach = new Rectangle(spriteBounds);
        reach.grow(28, 18);
        if (reach.contains(pointer) && interactiveAt(pointer.x, pointer.y)) {
            yielding = true;
            pointerLeftOfSprite = pointer.x < centerX;
            parkOffControls(pointer);
            return;
        }
        if (yielding) {
            int home = homeX(getWidth(), spriteBounds.width);
            Rectangle rest = new Rectangle(home, restingTop(getHeight(), spriteBounds.height),
                    spriteBounds.width, spriteBounds.height);
            rest.grow(36, 24);
            if (rest.contains(pointer) && interactiveAt(pointer.x, pointer.y)) {
                return;
            }
        }
        yielding = false;
        parkOffControls(null);
    }

    /**
     * Walks Pixel to the first spot whose body and speech bubble miss buttons
     * and text fields. A pointer, when present, is left outside the body.
     */
    private void parkOffControls(Point avoid) {
        int spriteW = spriteBounds.width;
        int spriteH = spriteBounds.height;
        if (spriteW < 20 || getWidth() < 80) {
            motion.aimDodge(0, 0);
            return;
        }
        int home = homeX(getWidth(), spriteW);
        int baseY = restingTop(getHeight(), spriteH);
        int[][] steps = {
                {0, 0}, {0, 72}, {0, 140}, {0, 210},
                {-72, 72}, {72, 72}, {-140, 140}, {140, 72},
                {-200, 210}, {0, 280}
        };
        for (int[] step : steps) {
            int x = clamp(home + step[0], 10, Math.max(10, getWidth() - spriteW - 10));
            int y = clamp(baseY - step[1], 8, Math.max(8, getHeight() - spriteH - 8));
            if (avoid != null && new Rectangle(x, y, spriteW, spriteH).contains(avoid)) {
                continue;
            }
            if (!coversControls(x, y, spriteW, spriteH)) {
                motion.aimDodge(x - home, baseY - y);
                return;
            }
        }
        motion.aimDodge(avoid != null && avoid.x < home + spriteW / 2 ? 120 : -120, 160);
    }

    private boolean coversControls(int x, int y, int spriteW, int spriteH) {
        int bubbleW = Math.min(300, Math.max(220, (int) (getWidth() * 0.2)));
        int bubbleH = minimal ? 132 : 176;
        int bubbleLeft = bubbleX(getWidth(), x, spriteW, bubbleW);
        int bubbleTop = Math.max(8, y + spriteH / 5);
        return hitsControl(x, y, spriteW, spriteH) || hitsControl(bubbleLeft, bubbleTop, bubbleW, bubbleH);
    }

    private boolean hitsControl(int x, int y, int w, int h) {
        int[][] samples = {{12, 12}, {w / 2, 12}, {w - 12, h / 2}, {w / 2, h - 14}, {12, h - 14}};
        for (int[] sample : samples) {
            int px = x + sample[0];
            int py = y + sample[1];
            if (px < 0 || py < 0 || px >= getWidth() || py >= getHeight()) {
                continue;
            }
            if (interactiveAt(px, py)) {
                return true;
            }
        }
        return false;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private boolean ownedDialogOpen() {
        Window window = SwingUtilities.getWindowAncestor(this);
        if (window == null) {
            return false;
        }
        for (Window owned : window.getOwnedWindows()) {
            if (owned.isShowing()) {
                return true;
            }
        }
        return false;
    }

    private boolean interactiveAt(int x, int y) {
        Window window = SwingUtilities.getWindowAncestor(this);
        if (!(window instanceof RootPaneContainer root)) {
            return false;
        }
        Container content = root.getContentPane();
        Point point = SwingUtilities.convertPoint(this, x, y, content);
        if (point.x < 0 || point.y < 0 || point.x >= content.getWidth() || point.y >= content.getHeight()) {
            return false;
        }
        Component deep = SwingUtilities.getDeepestComponentAt(content, point.x, point.y);
        return isInteractive(deep);
    }

    private static boolean isInteractive(Component component) {
        for (Component current = component; current != null; current = current.getParent()) {
            if (current instanceof AbstractButton
                    || current instanceof JTextComponent
                    || current instanceof JComboBox<?>
                    || current instanceof JSpinner
                    || current instanceof JSlider
                    || current instanceof JList<?>
                    || current instanceof JTable
                    || current instanceof JTree
                    || current instanceof JScrollBar) {
                return true;
            }
            if (current instanceof JTabbedPane && current == component) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean contains(int x, int y) {
        if (!isVisible()) {
            return false;
        }
        if (bubbleBounds.contains(x, y)) {
            return true;
        }
        return spriteBounds.contains(x, y) && !interactiveAt(x, y);
    }
}
