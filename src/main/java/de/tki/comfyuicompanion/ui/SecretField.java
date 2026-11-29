package de.tki.comfyuicompanion.ui;

import javax.swing.JPasswordField;

/**
 * Password field with FlatLaf's built-in show/hide reveal button.
 */
public final class SecretField {

    private SecretField() {
    }

    public static JPasswordField create(String value) {
        JPasswordField field = new JPasswordField(value == null ? "" : value);
        field.putClientProperty("JPasswordField.showRevealButton", Boolean.TRUE);
        field.setEchoChar('\u2022');
        return field;
    }

    public static String value(JPasswordField field) {
        if (field == null) {
            return "";
        }
        return new String(field.getPassword()).trim();
    }
}
