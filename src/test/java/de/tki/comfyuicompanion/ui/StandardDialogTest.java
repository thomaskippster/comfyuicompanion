package de.tki.comfyuicompanion.ui;

import de.tki.comfyuicompanion.ui.theme.DesignTokens;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPanel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StandardDialogTest {

    @Test
    void stackedHeaderKeepsTitleAboveActions() {
        JFrame owner = new JFrame();
        StandardDialog dialog = new StandardDialog(owner, "Test");
        JButton close = new JButton("Close");
        JPanel bar = dialog.createButtonBar(close);
        JPanel header = dialog.createStackedHeader("Heading", bar);
        dialog.finish(640, 480);
        assertEquals(DesignTokens.SPACE_5, header.getBorder().getBorderInsets(header).left);
        assertTrue(header.getComponentCount() >= 2);
        assertTrue(close.getPreferredSize().height >= DesignTokens.HIT_TARGET);
        dialog.dispose();
        owner.dispose();
    }
}
