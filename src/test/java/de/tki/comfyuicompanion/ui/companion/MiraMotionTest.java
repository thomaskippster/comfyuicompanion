package de.tki.comfyuicompanion.ui.companion;

import de.tki.comfyuicompanion.service.companion.CompanionAction;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class MiraMotionTest {

    @Test
    void walksAndJumpsWhenMotionIsAllowed() {
        MiraMotion motion = new MiraMotion();
        boolean walked = false;
        boolean jumped = false;
        double start = motion.walkPosition();
        for (int i = 0; i < 400; i++) {
            motion.tick(false, false, false);
            if (motion.pose() == MiraMotion.Pose.WALK) {
                walked = true;
            }
            if (motion.pose() == MiraMotion.Pose.JUMP && motion.lift() > 0.4) {
                jumped = true;
            }
        }
        assertTrue(walked);
        assertTrue(jumped);
        assertNotEquals(start, motion.walkPosition());
    }

    @Test
    void reduceMotionStaysPutAndTalksWithoutTravel() {
        MiraMotion motion = new MiraMotion();
        motion.tick(true, true, false);
        assertEquals(MiraMotion.Pose.TALK, motion.pose());
        assertEquals(0, motion.walkPosition());
        assertTrue(motion.mouthOpen() || motion.pose() == MiraMotion.Pose.TALK);
        motion.tick(true, false, true);
        assertEquals(MiraMotion.Pose.TALK, motion.pose());
    }

    @Test
    void keyedFramesCropAwayTheMagentaAndComposeASheet() throws Exception {
        MiraSprites sprites = new MiraSprites();
        sprites.awaitReady();
        assertTrue(sprites.hasFrames());
        BufferedImage idle = sprites.image(MiraSprites.Frame.IDLE);
        assertEquals(0, idle.getRGB(0, 0) >>> 24, "corner stays transparent");
        assertTrue(Math.max(idle.getWidth(), idle.getHeight()) <= 640);
        MiraSprites again = new MiraSprites();
        again.awaitReady();
        assertSame(idle, again.image(MiraSprites.Frame.IDLE));
        MiraSprites.Frame[] order = {
                MiraSprites.Frame.IDLE, MiraSprites.Frame.BLINK, MiraSprites.Frame.FLICKER, MiraSprites.Frame.THINK,
                MiraSprites.Frame.WALK_A, MiraSprites.Frame.WALK_C, MiraSprites.Frame.WALK_B,
                MiraSprites.Frame.HOP, MiraSprites.Frame.JUMP,
                MiraSprites.Frame.WAVE, MiraSprites.Frame.TALK
        };
        int cell = 180;
        BufferedImage sheet = new BufferedImage(cell * order.length, cell + 24, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setColor(new Color(0xF6F3FF));
        g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        g.setColor(new Color(0x1A1430));
        for (int i = 0; i < order.length; i++) {
            BufferedImage frame = sprites.image(order[i]);
            assertNotNull(frame);
            int h = cell - 8;
            int w = (int) Math.round(h * (frame.getWidth() / (double) frame.getHeight()));
            g.drawImage(frame, i * cell + (cell - w) / 2, 4, w, h, null);
            g.drawString(order[i].name(), i * cell + 8, cell + 16);
        }
        g.dispose();
        Path dir = Path.of("target", "companion-preview");
        Files.createDirectories(dir);
        ImageIO.write(sheet, "png", dir.resolve("pixel-pose-sheet.png").toFile());
        int head = Math.max(1, idle.getHeight() * 58 / 100);
        BufferedImage close = new BufferedImage(idle.getWidth(), head, BufferedImage.TYPE_INT_RGB);
        Graphics2D cg = close.createGraphics();
        cg.setColor(new Color(0xF6F3FF));
        cg.fillRect(0, 0, close.getWidth(), close.getHeight());
        cg.drawImage(idle, 0, 0, null);
        cg.dispose();
        ImageIO.write(close, "png", dir.resolve("pixel-closeup.png").toFile());
    }

    private static void writeFrame(JFrame frame, Path file) throws Exception {
        BufferedImage image = new BufferedImage(frame.getWidth(), frame.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        frame.paint(g);
        g.dispose();
        ImageIO.write(image, "png", file.toFile());
    }

    @Test
    void dodgeEasesIntoAWalkInsteadOfJumping() {
        MiraMotion motion = new MiraMotion();
        motion.aimDodge(140);
        int previous = 0;
        for (int i = 0; i < 20; i++) {
            motion.tick(false, false, false);
            int now = motion.dodgePixels();
            assertTrue(now >= previous);
            assertTrue(now < 140);
            previous = now;
        }
        assertTrue(previous > 80);
        assertTrue(motion.stridePhase() > 1);
        assertEquals(MiraMotion.Pose.WALK, motion.pose());
        motion.aimDodge(0);
        motion.tick(false, false, false);
        assertTrue(motion.dodgePixels() < previous);
    }

    @Test
    void reduceMotionSnapsAside() {
        MiraMotion motion = new MiraMotion();
        motion.aimDodge(-60);
        motion.tick(true, false, false);
        assertEquals(-60, motion.dodgePixels());
        assertEquals(0, motion.stridePhase());
    }

    @Test
    void quietModeStirsOnlyAfterALongIdle() {
        MiraMotion motion = new MiraMotion();
        for (int i = 0; i < MiraMotion.QUIET_STIR_TICKS - 1; i++) {
            motion.tick(false, false, false, true);
            assertEquals(MiraMotion.Pose.IDLE, motion.pose());
        }
        motion.tick(false, false, false, true);
        assertEquals(MiraMotion.Pose.HOP, motion.pose());
        for (int i = 0; i < 30; i++) {
            motion.tick(false, false, false, true);
        }
        assertEquals(MiraMotion.Pose.IDLE, motion.pose());
    }

    @Test
    void spriteStepsOffAButtonAndLeavesTheBubbleClickable() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
          try {
            JFrame frame = new JFrame("pixel-dodge");
            JPanel content = new JPanel(null);
            JButton launch = new JButton("Launch");
            content.add(launch);
            frame.setContentPane(content);
            AnimeCompanionPanel bubble = new AnimeCompanionPanel(new AnimeCompanionPanel.Listener() {
                public void onAction(CompanionAction action) {}
                public void onSnooze(String hintId) {}
                public void onEnabledChanged(boolean enabled) {}
                public void onMinimalChanged(boolean minimal) {}
                public void onScaleChanged(int percent) {}
                public void onSideChanged(boolean left) {}
                public void onShowAll() {}
                public void onTalk() {}
            });
            MiraOverlay overlay = new MiraOverlay(bubble);
            frame.setGlassPane(overlay);
            overlay.setVisible(true);
            frame.setSize(980, 720);
            frame.setVisible(true);
            overlay.setBounds(0, 0, frame.getRootPane().getWidth(), frame.getRootPane().getHeight());
            overlay.layoutParts();
            java.awt.Component sprite = overlay.getComponent(0);
            int footX = sprite.getX() + sprite.getWidth() / 2 + 20;
            int footY = sprite.getY() + sprite.getHeight() - 18;
            Point inContent = SwingUtilities.convertPoint(overlay, footX, footY, content);
            launch.setBounds(inContent.x - 50, inContent.y - 16, 140, 40);
            int startX = sprite.getX();
            int startY = sprite.getY();
            Path shots = Path.of("target", "companion-preview");
            Files.createDirectories(shots);
            writeFrame(frame, shots.resolve("pixel-dodge-before.png"));
            assertTrue(overlay.contains(footX, footY) || overlay.contains(sprite.getX() + 12, sprite.getY() + 12),
                    "Pixel stays grabbable even over a button");
            assertTrue(overlay.contains(sprite.getX() + 12, sprite.getY() + 12), "empty space under the body still belongs to Pixel");
            for (int i = 0; i < 18; i++) {
                overlay.steer(new Point(footX, footY));
                overlay.motion().tick(false, false, false);
                overlay.layoutParts();
            }
            assertTrue(sprite.getX() < startX - 24 || sprite.getY() < startY - 24, "Pixel walks clear of the pointer");
            assertFalse(sprite.getBounds().contains(footX, footY));
            writeFrame(frame, shots.resolve("pixel-dodge-after.png"));
            frame.dispose();
          } catch (Exception ex) {
            throw new RuntimeException(ex);
          }
        });
    }

    @Test
    void pixelStepsOffACoveredButtonWithoutThePointer() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JFrame frame = new JFrame("pixel-park");
            JPanel content = new JPanel(null);
            JButton download = new JButton("Download Models");
            content.add(download);
            frame.setContentPane(content);
            MiraOverlay overlay = new MiraOverlay(bubble());
            frame.setGlassPane(overlay);
            overlay.setVisible(true);
            frame.setSize(980, 720);
            frame.setVisible(true);
            overlay.setBounds(0, 0, frame.getRootPane().getWidth(), frame.getRootPane().getHeight());
            overlay.layoutParts();
            java.awt.Component sprite = overlay.getComponent(0);
            int footX = sprite.getX() + sprite.getWidth() / 2;
            int footY = sprite.getY() + sprite.getHeight() - 16;
            Point inContent = SwingUtilities.convertPoint(overlay, footX, footY, content);
            download.setBounds(inContent.x - 80, inContent.y - 16, 180, 40);
            for (int i = 0; i < 22; i++) {
                overlay.steer(new Point(12, 12));
                overlay.motion().tick(false, false, false);
                overlay.layoutParts();
            }
            assertFalse(sprite.getBounds().intersects(new java.awt.Rectangle(
                    SwingUtilities.convertPoint(content, download.getX(), download.getY(), overlay),
                    download.getSize())), "Pixel leaves a button he was standing on");
            frame.dispose();
        });
    }

    @Test
    void pixelHidesWhileADialogIsOpen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JFrame frame = new JFrame("pixel-dialog");
            frame.setContentPane(new JPanel(null));
            MiraOverlay overlay = new MiraOverlay(bubble());
            frame.setGlassPane(overlay);
            overlay.setVisible(true);
            frame.setSize(900, 640);
            frame.setVisible(true);
            overlay.setBounds(0, 0, frame.getRootPane().getWidth(), frame.getRootPane().getHeight());
            overlay.layoutParts();
            assertTrue(overlay.getComponent(0).isVisible());
            JDialog dialog = new JDialog(frame, "Alle Vorschläge", false);
            dialog.setSize(320, 200);
            dialog.setVisible(true);
            overlay.layoutParts();
            assertFalse(overlay.getComponent(0).isVisible(), "Pixel steps behind an open dialog");
            assertFalse(overlay.getComponent(1).isVisible());
            assertFalse(overlay.contains(40, 40));
            dialog.dispose();
            overlay.layoutParts();
            assertTrue(overlay.getComponent(0).isVisible());
            frame.dispose();
        });
    }

    @Test
    void pixelStaysVisibleWhenATooltipWindowPopsUp() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JFrame frame = new JFrame("pixel-tip");
            frame.setContentPane(new JPanel(null));
            MiraOverlay overlay = new MiraOverlay(bubble());
            frame.setGlassPane(overlay);
            overlay.setVisible(true);
            frame.setSize(900, 640);
            frame.setVisible(true);
            overlay.setBounds(0, 0, frame.getRootPane().getWidth(), frame.getRootPane().getHeight());
            overlay.layoutParts();
            javax.swing.JWindow tip = new javax.swing.JWindow(frame);
            tip.setSize(80, 24);
            tip.setVisible(true);
            overlay.layoutParts();
            assertTrue(overlay.getComponent(0).isVisible(), "a tooltip must not hide Pixel");
            assertFalse(MiraOverlay.isBlockingDialog(tip));
            tip.dispose();
            frame.dispose();
        });
    }

    private static AnimeCompanionPanel bubble() {
        return new AnimeCompanionPanel(new AnimeCompanionPanel.Listener() {
            public void onAction(CompanionAction action) {}
            public void onSnooze(String hintId) {}
            public void onEnabledChanged(boolean enabled) {}
            public void onMinimalChanged(boolean minimal) {}
            public void onScaleChanged(int percent) {}
            public void onSideChanged(boolean left) {}
            public void onShowAll() {}
            public void onTalk() {}
        });
    }

    @Test
    void expandedPixelDoesNotDodgeSoTalkStaysClickable() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JFrame frame = new JFrame("pixel-expand");
            frame.setContentPane(new JPanel(null));
            MiraOverlay overlay = new MiraOverlay(bubble());
            frame.setGlassPane(overlay);
            overlay.setVisible(true);
            frame.setSize(980, 720);
            frame.setVisible(true);
            overlay.setBounds(0, 0, frame.getRootPane().getWidth(), frame.getRootPane().getHeight());
            overlay.setExpanded(true);
            overlay.layoutParts();
            java.awt.Component sprite = overlay.getComponent(0);
            int startX = sprite.getX();
            int startY = sprite.getY();
            assertTrue(overlay.bubble().isVisible());
            assertTrue(overlay.contains(overlay.bubble().getX() + 24, overlay.bubble().getY() + 28));
            Point onSprite = new Point(sprite.getX() + 20, sprite.getY() + 20);
            for (int i = 0; i < 12; i++) {
                overlay.steer(onSprite);
                overlay.motion().tick(false, false, false);
                overlay.layoutParts();
            }
            assertEquals(startX, sprite.getX());
            assertEquals(startY, sprite.getY());
            overlay.setExpanded(false);
            overlay.layoutParts();
            assertFalse(overlay.bubble().isVisible());
            assertTrue(sprite.getWidth() < 100);
            frame.dispose();
        });
    }

    @Test
    void pixelCanBeDraggedAnywhereOnTheOverlay() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JFrame frame = new JFrame("pixel-drag");
            frame.setContentPane(new JPanel(null));
            MiraOverlay overlay = new MiraOverlay(bubble());
            frame.setGlassPane(overlay);
            overlay.setVisible(true);
            frame.setSize(980, 720);
            frame.setVisible(true);
            overlay.setBounds(0, 0, frame.getRootPane().getWidth(), frame.getRootPane().getHeight());
            overlay.layoutParts();
            java.awt.Component sprite = overlay.getComponent(0);
            int startX = sprite.getX();
            int startY = sprite.getY();
            int pressX = 20;
            int pressY = 20;
            sprite.dispatchEvent(new java.awt.event.MouseEvent(sprite,
                    java.awt.event.MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                    java.awt.event.InputEvent.BUTTON1_DOWN_MASK, pressX, pressY, 1, false,
                    java.awt.event.MouseEvent.BUTTON1));
            sprite.dispatchEvent(new java.awt.event.MouseEvent(sprite,
                    java.awt.event.MouseEvent.MOUSE_DRAGGED, System.currentTimeMillis(),
                    java.awt.event.InputEvent.BUTTON1_DOWN_MASK, pressX - 180, pressY - 220, 1, false,
                    java.awt.event.MouseEvent.BUTTON1));
            sprite.dispatchEvent(new java.awt.event.MouseEvent(sprite,
                    java.awt.event.MouseEvent.MOUSE_RELEASED, System.currentTimeMillis(),
                    0, pressX - 180, pressY - 220, 1, false,
                    java.awt.event.MouseEvent.BUTTON1));
            overlay.layoutParts();
            assertTrue(sprite.getX() < startX - 40 || sprite.getY() < startY - 40,
                    "Pixel follows the drag");
            frame.dispose();
        });
    }
}
