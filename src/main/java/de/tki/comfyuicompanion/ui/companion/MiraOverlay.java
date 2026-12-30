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
    private boolean expanded;
    private Integer parkedX;
    private Integer parkedY;
    private int bubbleWidth = 360;
    private boolean resizingBubble;
    private int resizeAnchorX;
    private int resizeAnchorWidth;
    private java.util.function.IntConsumer onBubbleWidthChanged;
    private boolean dragging;
    private boolean dragMoved;
    private int grabX;
    private int grabY;

    public MiraOverlay(AnimeCompanionPanel bubble) {
        this.bubble = bubble;
        setOpaque(false);
        setLayout(null);
        setFocusCycleRoot(true);
        bubble.useOverlayChrome();
        add(sprite);
        add(bubble);
        sprite.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.MOVE_CURSOR));
        java.awt.event.MouseAdapter drag = new java.awt.event.MouseAdapter() {
            @Override
            public void mousePressed(java.awt.event.MouseEvent event) {
                if (!javax.swing.SwingUtilities.isLeftMouseButton(event)) {
                    return;
                }
                dragging = true;
                dragMoved = false;
                java.awt.Point onOverlay = javax.swing.SwingUtilities.convertPoint(sprite, event.getPoint(), MiraOverlay.this);
                grabX = onOverlay.x - sprite.getX();
                grabY = onOverlay.y - sprite.getY();
            }

            @Override
            public void mouseReleased(java.awt.event.MouseEvent event) {
                if (!dragging) {
                    return;
                }
                dragging = false;
                if (!dragMoved) {
                    setExpanded(!expanded);
                    if (expanded) {
                        bubble.focusAsk();
                    }
                }
            }

            @Override
            public void mouseDragged(java.awt.event.MouseEvent event) {
                if (!dragging) {
                    return;
                }
                java.awt.Point onOverlay = javax.swing.SwingUtilities.convertPoint(sprite, event.getPoint(), MiraOverlay.this);
                int spriteW = Math.max(24, sprite.getWidth());
                int spriteH = Math.max(24, sprite.getHeight());
                int x = onOverlay.x - grabX;
                int y = onOverlay.y - grabY;
                int maxX = Math.max(10, getWidth() - spriteW - 10);
                int maxY = Math.max(8, getHeight() - spriteH - 8);
                parkedX = Math.max(10, Math.min(maxX, x));
                parkedY = Math.max(8, Math.min(maxY, y));
                if (Math.hypot(onOverlay.x - (sprite.getX() + grabX), onOverlay.y - (sprite.getY() + grabY)) > 6) {
                    dragMoved = true;
                }
                motion.aimDodge(0, 0);
                layoutParts();
                repaint();
            }
        };
        sprite.addMouseListener(drag);
        sprite.addMouseMotionListener(drag);
        java.awt.event.MouseAdapter resize = new java.awt.event.MouseAdapter() {
            @Override
            public void mousePressed(java.awt.event.MouseEvent event) {
                if (!atResizeEdge(event.getX())) {
                    return;
                }
                resizingBubble = true;
                resizeAnchorX = event.getXOnScreen();
                resizeAnchorWidth = bubbleWidth;
                event.consume();
            }

            @Override
            public void mouseReleased(java.awt.event.MouseEvent event) {
                if (!resizingBubble) {
                    return;
                }
                resizingBubble = false;
                if (onBubbleWidthChanged != null) {
                    onBubbleWidthChanged.accept(bubbleWidth);
                }
            }

            @Override
            public void mouseDragged(java.awt.event.MouseEvent event) {
                if (!resizingBubble) {
                    return;
                }
                int dx = event.getXOnScreen() - resizeAnchorX;
                int next = onLeft ? resizeAnchorWidth + dx : resizeAnchorWidth - dx;
                setBubbleWidth(next);
                event.consume();
            }

            @Override
            public void mouseMoved(java.awt.event.MouseEvent event) {
                bubble.setCursor(atResizeEdge(event.getX())
                        ? java.awt.Cursor.getPredefinedCursor(onLeft
                        ? java.awt.Cursor.E_RESIZE_CURSOR : java.awt.Cursor.W_RESIZE_CURSOR)
                        : java.awt.Cursor.getDefaultCursor());
            }
        };
        bubble.addMouseListener(resize);
        bubble.addMouseMotionListener(resize);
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

    public void setBubbleWidth(int width) {
        bubbleWidth = Math.max(260, Math.min(560, width));
        layoutParts();
        repaint();
    }

    public void setOnBubbleWidthChanged(java.util.function.IntConsumer onBubbleWidthChanged) {
        this.onBubbleWidthChanged = onBubbleWidthChanged;
    }

    private boolean atResizeEdge(int xInBubble) {
        int edge = onLeft ? bubble.getWidth() - xInBubble : xInBubble;
        return edge >= 0 && edge <= 14;
    }

    public void setOnLeft(boolean onLeft) {
        this.onLeft = onLeft;
    }

    public void setDocked(boolean docked) {
        setExpanded(!docked);
    }

    public boolean isDocked() {
        return !expanded;
    }

    public void setExpanded(boolean expanded) {
        this.expanded = expanded;
        if (expanded) {
            motion.aimDodge(0, 0);
        }
        layoutParts();
        repaint();
    }

    public boolean isExpanded() {
        return expanded;
    }

    public void setBubbleOpen(boolean bubbleOpen) {
        if (bubbleOpen) {
            setExpanded(true);
        } else {
            setExpanded(false);
        }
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
        motion.tick(reduceMotion, talking, freeze, !expanded);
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
        int cap = Math.max(72, (int) (width * (expanded ? 0.18 : 0.09)));
        int spriteW = Math.min(expanded ? (minimal ? 140 : 176) : 72, cap);
        int spriteH = Math.min(height - 24, spriteW * 2);
        if (ownedDialogOpen()) {
            sprite.setVisible(false);
            bubble.setVisible(false);
            spriteBounds.setBounds(0, 0, 0, 0);
            bubbleBounds.setBounds(0, 0, 0, 0);
            return;
        }
        sprite.setVisible(true);
        boolean showBubble = expanded;
        bubble.setVisible(showBubble);
        int margin = 10;
        int x = Math.max(margin, Math.min(width - spriteW - margin,
                (parkedX != null ? parkedX : homeX(width, spriteW)) + (dragging ? 0 : motion.dodgePixels())));
        int lift = dragging ? 0 : (int) (motion.lift() * Math.min(56, spriteH / 6.0));
        int baseY = parkedY != null ? parkedY : restingTop(height, spriteH);
        int y = Math.max(8, baseY - lift - (dragging ? 0 : motion.bobPixels()) - (dragging ? 0 : motion.dodgeYPixels()));
        sprite.setBounds(x, y, spriteW, spriteH);
        spriteBounds.setBounds(sprite.getBounds());
        if (!showBubble) {
            bubbleBounds.setBounds(0, 0, 0, 0);
            bubble.setBounds(0, 0, 0, 0);
            return;
        }
        int bubbleW = Math.min(bubbleWidth, Math.max(260, width - spriteW - 36));
        int bubbleH = Math.min(height - 16, bubble.bubbleHeightFor(bubbleW));
        int bubbleX = bubbleX(width, x, spriteW, bubbleW);
        int bubbleY = Math.max(8, y + spriteH / 5);
        if (bubbleY + bubbleH > height - 8) {
            bubbleY = Math.max(8, height - bubbleH - 8);
        }
        bubble.setBounds(bubbleX, bubbleY, bubbleW, bubbleH);
        bubbleBounds.setBounds(bubble.getBounds());
    }

    /** Feet stay above the footer line. */
    private int restingTop(int height, int spriteH) {
        return height - spriteH - 32;
    }

    private int homeX(int width, int spriteW) {
        int margin = 10;
        return onLeft ? margin : width - spriteW - margin;
    }

    private int bubbleX(int width, int spriteX, int spriteW, int bubbleW) {
        if (onLeft) {
            return Math.min(width - bubbleW - 8, spriteX + spriteW - 28);
        }
        return Math.max(8, spriteX - bubbleW + 40);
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
        if (dragging || ownedDialogOpen()) {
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
        if (expanded) {
            motion.aimDodge(0, 0);
            yielding = false;
            return;
        }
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
        if (parkedX != null || parkedY != null) {
            motion.aimDodge(0, 0);
            return;
        }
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
            if (owned.isShowing() && isBlockingDialog(owned)) {
                return true;
            }
        }
        return false;
    }

    /** Tooltips and combo popups are owned JWindows; hiding Pixel for those looks like he vanished. */
    static boolean isBlockingDialog(Window owned) {
        if (owned == null || !owned.isShowing()) {
            return false;
        }
        if (owned instanceof javax.swing.JDialog) {
            return true;
        }
        if (owned instanceof javax.swing.JFrame) {
            return true;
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
        return spriteBounds.contains(x, y);
    }
}
