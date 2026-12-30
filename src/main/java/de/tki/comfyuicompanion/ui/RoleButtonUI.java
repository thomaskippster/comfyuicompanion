package de.tki.comfyuicompanion.ui;

import com.formdev.flatlaf.ui.FlatButtonUI;

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.Objects;

/**
 * Maps the existing accent / delete buttons onto the shared roles.
 * Ordinary buttons stay on the secondary colors installed by the theme.
 */
public class RoleButtonUI extends FlatButtonUI {

    private static final PropertyChangeListener ROLES = RoleButtonUI::onProperty;

    public RoleButtonUI() {
        super(false);
    }

    public static ComponentUI createUI(JComponent c) {
        return new RoleButtonUI();
    }

    @Override
    protected void installDefaults(AbstractButton b) {
        assignRole(b);
        super.installDefaults(b);
    }

    @Override
    protected void installListeners(AbstractButton b) {
        super.installListeners(b);
        b.addPropertyChangeListener(ROLES);
    }

    @Override
    protected void uninstallListeners(AbstractButton b) {
        super.uninstallListeners(b);
        b.removePropertyChangeListener(ROLES);
    }

    static String roleFor(AbstractButton button) {
        if (button instanceof GradientButton) {
            return null;
        }
        Object type = button.getClientProperty("JButton.buttonType");
        if ("accent".equals(type)) {
            return "primary";
        }
        String text = button.getText();
        if (text != null) {
            String trimmed = text.strip();
            if (trimmed.startsWith("Delete") || trimmed.startsWith("Remove")) {
                return "danger";
            }
        }
        return null;
    }

    /** Inline style, so the color survives even when the theme file style is ignored. */
    static String inlineStyle(String role) {
        if ("primary".equals(role)) {
            return "background: #6D28D9; foreground: #FFFFFF; hoverBackground: #7C3AED; pressedBackground: #5B21B6; disabledBackground: #6D28D9; disabledText: #E9D5FF; borderWidth: 0; arc: 12";
        }
        if ("danger".equals(role)) {
            return "background: #B91C1C; foreground: #FFFFFF; hoverBackground: #DC2626; pressedBackground: #991B1B; disabledBackground: #7F1D1D; disabledText: #FECACA; borderWidth: 0; arc: 12";
        }
        return null;
    }

    private static void assignRole(AbstractButton button) {
        if (button instanceof GradientButton) {
            return;
        }
        String role = roleFor(button);
        Object current = button.getClientProperty("FlatLaf.styleClass");
        if (!Objects.equals(role, current)) {
            button.putClientProperty("FlatLaf.styleClass", role);
        }
        String inline = inlineStyle(role);
        if (!Objects.equals(inline, button.getClientProperty("FlatLaf.style"))) {
            button.putClientProperty("FlatLaf.style", inline);
        }
    }

    private static void onProperty(PropertyChangeEvent event) {
        String name = event.getPropertyName();
        if (!"JButton.buttonType".equals(name) && !"text".equals(name)) {
            return;
        }
        if (!(event.getSource() instanceof AbstractButton button) || button instanceof GradientButton) {
            return;
        }
        String next = roleFor(button);
        String inline = inlineStyle(next);
        if (Objects.equals(next, button.getClientProperty("FlatLaf.styleClass"))
                && Objects.equals(inline, button.getClientProperty("FlatLaf.style"))) {
            return;
        }
        button.putClientProperty("FlatLaf.styleClass", next);
        button.putClientProperty("FlatLaf.style", inline);
        button.updateUI();
    }
}
