package de.tki.comfyuicompanion.ui;

import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import java.awt.Dimension;
import java.awt.FlowLayout;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WrapLayoutTest {

    @Test
    void minimumLayoutSizeMatchesPreferredSize() {
        JPanel panel = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 8));
        panel.setSize(400, 200);
        JPanel child = new JPanel();
        child.setPreferredSize(new Dimension(120, 40));
        panel.add(child);

        WrapLayout layout = (WrapLayout) panel.getLayout();
        assertEquals(layout.preferredLayoutSize(panel), layout.minimumLayoutSize(panel));
    }
}
