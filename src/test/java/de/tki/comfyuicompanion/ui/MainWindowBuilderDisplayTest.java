package de.tki.comfyuicompanion.ui;

import org.junit.jupiter.api.Test;

import javax.swing.JFrame;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Rectangle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MainWindowBuilderDisplayTest {

    @Test
    void fullHdWorkAreaFillsTheScreenWithoutChangingMediaPresets() {
        JFrame frame = new JFrame();
        MainWindowBuilder.applyWorkArea(frame, new Rectangle(0, 0, 1920, 1040));
        assertEquals(1920, frame.getWidth());
        assertEquals(1040, frame.getHeight());
        assertTrue((frame.getExtendedState() & Frame.MAXIMIZED_BOTH) != 0);
        assertEquals(new Dimension(1280, 720), frame.getMinimumSize());
        frame.dispose();
    }

    @Test
    void smallerDesktopsStayInsideTheWorkArea() {
        JFrame frame = new JFrame();
        MainWindowBuilder.applyWorkArea(frame, new Rectangle(0, 0, 1366, 768));
        assertEquals(1366, frame.getWidth());
        assertEquals(768, frame.getHeight());
        assertEquals(0, frame.getExtendedState() & Frame.MAXIMIZED_BOTH);
        frame.dispose();
    }
}
