package de.tki.comfyuicompanion.ui.blueprint;

import com.formdev.flatlaf.FlatClientProperties;
import de.tki.comfyuicompanion.ui.ThemeManager;
import de.tki.comfyuicompanion.ui.icons.AppIcon;
import de.tki.comfyuicompanion.ui.icons.SvgIconFactory;
import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import de.tki.comfyuicompanion.ui.UiKit;

/**
 * Top navigation sub-tab switcher for the Blueprint Gallery tab.
 * Manages toggle buttons and transitions between My Workflow Vault,
 * Comfy.org Blueprints, Civitai Workflows, and Hugging Face Workflows.
 */
public class BlueprintSubTabBar extends JPanel {

    private final JToggleButton btnSubVault;
    private final JToggleButton btnSubComfy;
    private final JToggleButton btnSubCivitai;
    private final JToggleButton btnSubHf;
    private final ButtonGroup subGroup = new ButtonGroup();

    private Runnable onVaultSelected;
    private Runnable onComfySelected;
    private Runnable onCivitaiSelected;
    private Runnable onHfSelected;

    /**
     * Constructs a new BlueprintSubTabBar with default pill-styled toggle buttons.
     */
    public BlueprintSubTabBar() {
        setLayout(new BorderLayout(15, 0));
        setOpaque(false);
        setBorder(new EmptyBorder(10, 15, 6, 15));

        JPanel switchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        switchPanel.setOpaque(false);

        btnSubVault = createPillButton("My Workflow Vault", AppIcon.ARCHIVE, 175, true);
        btnSubComfy = createPillButton("Comfy.org Blueprints", AppIcon.BLUEPRINT_GALLERY, 185, false);
        btnSubCivitai = createPillButton("Civitai Workflows", AppIcon.DOWNLOAD_MANAGER, 165, false);
        btnSubHf = createPillButton("Hugging Face Workflows", AppIcon.MODEL_HUB, 185, false);

        subGroup.add(btnSubVault);
        subGroup.add(btnSubComfy);
        subGroup.add(btnSubCivitai);
        subGroup.add(btnSubHf);

        btnSubVault.addActionListener(e -> {
            if (onVaultSelected != null) onVaultSelected.run();
        });
        btnSubComfy.addActionListener(e -> {
            if (onComfySelected != null) onComfySelected.run();
        });
        btnSubCivitai.addActionListener(e -> {
            if (onCivitaiSelected != null) onCivitaiSelected.run();
        });
        btnSubHf.addActionListener(e -> {
            if (onHfSelected != null) onHfSelected.run();
        });

        switchPanel.add(btnSubVault);
        switchPanel.add(btnSubComfy);
        switchPanel.add(btnSubCivitai);
        switchPanel.add(btnSubHf);
        add(switchPanel, BorderLayout.WEST);
        updateTheme(ThemeManager.isDarkMode());
    }

    private JToggleButton createPillButton(String title, AppIcon icon, int width, boolean selected) {
        JToggleButton btn = new JToggleButton(title, SvgIconFactory.get(icon, 15), selected);
        btn.setFont(UiKit.font(Font.BOLD, 12));
        btn.setPreferredSize(new Dimension(width, 36));
        btn.setFocusPainted(false);
        btn.addItemListener(e -> applyPillStyle(btn, ThemeManager.isDarkMode()));
        return btn;
    }

    public void updateTheme(boolean darkMode) {
        applyPillStyle(btnSubVault, darkMode);
        applyPillStyle(btnSubComfy, darkMode);
        applyPillStyle(btnSubCivitai, darkMode);
        applyPillStyle(btnSubHf, darkMode);
        repaint();
    }

    private static void applyPillStyle(JToggleButton btn, boolean darkMode) {
        if (btn == null) {
            return;
        }
        if (btn.isSelected()) {
            btn.putClientProperty(FlatClientProperties.STYLE,
                    "arc: 8; background: #6D28D9; foreground: #FFFFFF; hoverBackground: #7C3AED; borderColor: #A855F7");
        } else {
            String bg = darkMode ? "#141726" : "#FFFFFF";
            String fg = darkMode ? "#F4F1FF" : "#1A1430";
            String hover = darkMode ? "#1C2136" : "#F3EEFF";
            String border = darkMode ? "#24283A" : "#E4DCF7";
            btn.putClientProperty(FlatClientProperties.STYLE,
                    "arc: 8; background: " + bg + "; foreground: " + fg
                            + "; hoverBackground: " + hover + "; borderColor: " + border);
        }
        btn.setForeground(btn.isSelected() ? Color.WHITE : CreativeStudioPalette.text(darkMode));
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (btnSubVault != null) {
            updateTheme(ThemeManager.isDarkMode());
        }
    }

    /** Sets the callback invoked when My Workflow Vault tab is selected. */
    public void setOnVaultSelected(Runnable callback) { this.onVaultSelected = callback; }

    /** Sets the callback invoked when Comfy.org Blueprints tab is selected. */
    public void setOnComfySelected(Runnable callback) { this.onComfySelected = callback; }

    /** Sets the callback invoked when Civitai Workflows tab is selected. */
    public void setOnCivitaiSelected(Runnable callback) { this.onCivitaiSelected = callback; }

    /** Sets the callback invoked when Hugging Face Workflows tab is selected. */
    public void setOnHfSelected(Runnable callback) { this.onHfSelected = callback; }

    /** Returns the My Workflow Vault toggle button. */
    public JToggleButton getBtnSubVault() { return btnSubVault; }

    /** Returns the Comfy.org Blueprints toggle button. */
    public JToggleButton getBtnSubComfy() { return btnSubComfy; }

    /** Returns the Civitai Workflows toggle button. */
    public JToggleButton getBtnSubCivitai() { return btnSubCivitai; }

    /** Returns the Hugging Face Workflows toggle button. */
    public JToggleButton getBtnSubHf() { return btnSubHf; }
}
