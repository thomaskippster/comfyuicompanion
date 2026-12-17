package de.tki.comfyuicompanion.ui.companion;

import de.tki.comfyuicompanion.service.companion.CompanionAction;
import de.tki.comfyuicompanion.service.companion.CompanionHint;
import de.tki.comfyuicompanion.service.companion.CompanionMood;
import de.tki.comfyuicompanion.ui.GradientButton;
import de.tki.comfyuicompanion.ui.ThemeManager;
import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Side card for Pixel: German speech bubble and a one-click action.
 */
public class AnimeCompanionPanel extends JPanel {

    public interface Listener {
        void onAction(CompanionAction action);

        void onSnooze(String hintId);

        void onEnabledChanged(boolean enabled);

        void onMinimalChanged(boolean minimal);

        void onScaleChanged(int percent);

        void onSideChanged(boolean left);

        void onShowAll();

        void onTalk();
    }

    private final Listener listener;
    private final CompanionCharacterView character = new CompanionCharacterView();
    private final JLabel title = new JLabel("Ich bin da");
    private final JTextArea message = new JTextArea("Sag Bescheid, wenn ich mithelfen soll.");
    private final JLabel more = new JLabel(" ");
    private final GradientButton actionButton = new GradientButton("Los");
    private final JButton laterButton = new JButton("Später");
    private final JCheckBox minimalBox = new JCheckBox("Minimal");
    private final JComboBox<String> scaleBox = new JComboBox<>(new String[]{"Klein", "Normal", "Groß"});
    private final JComboBox<String> sideBox = new JComboBox<>(new String[]{"Rechts", "Links"});
    private final JPanel controls = new JPanel();
    private JPanel headerPanel;
    private CompanionHint current;
    private boolean minimal;
    private int scalePercent = 100;
    private boolean adjusting;
    private boolean overlayMode;
    private String fullMessage = "";
    private int shownChars;

    public AnimeCompanionPanel(Listener listener) {
        this.listener = listener;
        setName("animeCompanionPanel");
        setOpaque(false);
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 12, 14, 12));

        JLabel name = new JLabel("Pixel");
        name.setFont(new Font("SansSerif", Font.BOLD, 18));
        JLabel role = new JLabel("Technical companion");
        role.setFont(new Font("SansSerif", Font.PLAIN, 12));
        JButton hide = new JButton("Aus");
        hide.setName("companionHide");
        hide.addActionListener(e -> {
            if (listener != null) {
                listener.onEnabledChanged(false);
            }
        });
        JPanel header = new JPanel(new BorderLayout());
        headerPanel = header;
        header.setOpaque(false);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(name);
        titles.add(role);
        header.add(titles, BorderLayout.CENTER);
        header.add(hide, BorderLayout.EAST);

        title.setFont(new Font("SansSerif", Font.BOLD, 14));
        title.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        message.setColumns(18);
        message.setRows(4);
        message.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        message.setEditable(false);
        message.setLineWrap(true);
        message.setWrapStyleWord(true);
        message.setOpaque(false);
        message.setFont(new Font("SansSerif", Font.PLAIN, 13));
        message.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));

        actionButton.setName("companionAction");
        actionButton.addActionListener(e -> {
            if (listener != null && current != null) {
                listener.onAction(current.action());
            }
        });
        laterButton.addActionListener(e -> {
            if (listener != null && current != null) {
                listener.onSnooze(current.id());
            }
        });
        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        buttons.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.X_AXIS));
        buttons.add(actionButton);
        buttons.add(Box.createHorizontalStrut(8));
        buttons.add(laterButton);
        JButton talkButton = new JButton("Talk");
        talkButton.setName("companionTalk");
        talkButton.addActionListener(e -> {
            if (listener != null) {
                listener.onTalk();
            }
        });
        buttons.add(Box.createHorizontalStrut(8));
        buttons.add(talkButton);
        JButton allButton = new JButton("Alle Vorschläge");
        allButton.setName("companionAll");
        allButton.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        allButton.addActionListener(e -> {
            if (listener != null) {
                listener.onShowAll();
            }
        });
        JPanel buttonStack = new JPanel();
        buttonStack.setOpaque(false);
        buttonStack.setLayout(new BoxLayout(buttonStack, BoxLayout.Y_AXIS));
        buttonStack.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        buttons.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        buttonStack.add(buttons);
        buttonStack.add(Box.createVerticalStrut(4));
        buttonStack.add(allButton);

        more.setFont(new Font("SansSerif", Font.PLAIN, 11));

        JPanel bubble = new JPanel();
        bubble.setOpaque(false);
        bubble.setLayout(new BoxLayout(bubble, BoxLayout.Y_AXIS));
        bubble.add(title);
        bubble.add(message);
        bubble.add(Box.createVerticalStrut(6));
        bubble.add(buttonStack);
        bubble.add(Box.createVerticalStrut(4));
        bubble.add(more);

        minimalBox.addActionListener(e -> {
            if (!adjusting && listener != null) {
                listener.onMinimalChanged(minimalBox.isSelected());
            }
        });
        scaleBox.setSelectedIndex(1);
        scaleBox.addActionListener(e -> {
            if (!adjusting && listener != null) {
                listener.onScaleChanged(scaleForIndex(scaleBox.getSelectedIndex()));
            }
        });
        sideBox.addActionListener(e -> {
            if (!adjusting && listener != null) {
                listener.onSideChanged(sideBox.getSelectedIndex() == 1);
            }
        });
        controls.setOpaque(false);
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
        controls.add(minimalBox);
        controls.add(Box.createVerticalStrut(4));
        controls.add(scaleBox);
        controls.add(Box.createVerticalStrut(4));
        controls.add(sideBox);

        add(header, BorderLayout.NORTH);
        add(character, BorderLayout.CENTER);
        JPanel south = new JPanel();
        south.setOpaque(false);
        south.setLayout(new BoxLayout(south, BoxLayout.Y_AXIS));
        south.add(bubble);
        south.add(Box.createVerticalStrut(8));
        south.add(controls);
        add(south, BorderLayout.SOUTH);
        applyChrome();
        applySize();
    }

    public void present(CompanionHint hint, int furtherCount) {
        current = hint;
        if (hint == null) {
            presentIdle();
            return;
        }
        title.setText(hint.title());
        fullMessage = hint.message() == null ? "" : hint.message();
        shownChars = overlayMode ? 0 : fullMessage.length();
        message.setText(fullMessage.substring(0, shownChars));
        message.setPreferredSize(new Dimension(overlayMode ? 210 : 230, overlayMode ? 54 : 78));
        character.setMood(hint.mood());
        boolean hasAction = hint.action() != null && hint.action() != CompanionAction.NONE
                && hint.actionLabel() != null && !hint.actionLabel().isBlank();
        actionButton.setVisible(hasAction);
        actionButton.setText(hasAction ? hint.actionLabel() : "Los");
        laterButton.setVisible(!hint.suggestion());
        more.setText(furtherCount > 0 ? furtherCount + " weitere Hinweise" : " ");
        revalidate();
        repaint();
    }

    public void presentSpeech(String heading, String line) {
        present(new CompanionHint("voice", CompanionMood.HAPPY, heading, line, "", CompanionAction.NONE, true), 0);
    }

    public void presentIdle() {
        current = null;
        title.setText("Pixel");
        fullMessage = "I'm here. Hover over me, or press Talk and speak English.";
        shownChars = fullMessage.length();
        message.setText(fullMessage);
        message.setPreferredSize(new Dimension(overlayMode ? 210 : 230, overlayMode ? 54 : 78));
        character.setMood(CompanionMood.HAPPY);
        actionButton.setVisible(false);
        laterButton.setVisible(false);
        more.setText(" ");
        revalidate();
        repaint();
    }

    public void applyPreferences(boolean minimal, int scalePercent, boolean left) {
        adjusting = true;
        try {
            this.minimal = minimal;
            this.scalePercent = Math.max(80, Math.min(130, scalePercent));
            minimalBox.setSelected(minimal);
            scaleBox.setSelectedIndex(this.scalePercent >= 120 ? 2 : this.scalePercent <= 90 ? 0 : 1);
            sideBox.setSelectedIndex(left ? 1 : 0);
            controls.setVisible(!minimal && !overlayMode);
            applySize();
        } finally {
            adjusting = false;
        }
        revalidate();
    }

    public void useOverlayChrome() {
        overlayMode = true;
        character.setVisible(false);
        controls.setVisible(false);
        if (headerPanel != null) {
            headerPanel.setVisible(false);
        }
        message.setRows(3);
        setPreferredSize(new Dimension(248, 176));
        setMaximumSize(new Dimension(260, 190));
        revalidate();
    }

    public boolean revealTick(boolean instant) {
        if (fullMessage.isEmpty()) {
            return false;
        }
        if (instant || shownChars >= fullMessage.length()) {
            if (shownChars >= fullMessage.length() && fullMessage.equals(message.getText())) {
                return false;
            }
            shownChars = fullMessage.length();
        } else {
            shownChars = Math.min(fullMessage.length(), shownChars + 2);
        }
        message.setText(fullMessage.substring(0, shownChars));
        return true;
    }

    public boolean isTalking() {
        return current != null;
    }

    public CompanionHint currentHint() {
        return current;
    }

    public void refreshTheme() {
        applyChrome();
        repaint();
    }

    public void setAnimationRunning(boolean running) {
        character.setAnimationRunning(running);
    }

    private void applyChrome() {
        boolean dark = ThemeManager.isDarkMode();
        Color text = CreativeStudioPalette.text(dark);
        Color secondary = CreativeStudioPalette.textSecondary(dark);
        title.setForeground(text);
        message.setForeground(text);
        message.setCaretColor(text);
        more.setForeground(secondary);
        minimalBox.setForeground(text);
        colorLabels(this, text, secondary);
    }

    private void colorLabels(java.awt.Container parent, Color text, Color secondary) {
        for (java.awt.Component child : parent.getComponents()) {
            if (child == more) {
                more.setForeground(secondary);
            } else if (child instanceof JLabel label) {
                label.setForeground(text);
            } else if (child instanceof java.awt.Container nested && !(child instanceof JComboBox)) {
                colorLabels(nested, text, secondary);
            }
        }
    }

    private void applySize() {
        int width = (minimal ? 188 : 280) * scalePercent / 100;
        int portrait = (minimal ? 180 : 250) * scalePercent / 100;
        character.setPreferredSize(new Dimension(width - 24, portrait));
        setPreferredSize(new Dimension(width, minimal ? 520 : 760));
        setMinimumSize(new Dimension(170, 360));
    }

    private static int scaleForIndex(int index) {
        return switch (index) {
            case 0 -> 80;
            case 2 -> 120;
            default -> 100;
        };
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        boolean dark = ThemeManager.isDarkMode();
        g2.setColor(CreativeStudioPalette.card(dark));
        int arc = de.tki.comfyuicompanion.ui.theme.DesignTokens.RADIUS_CARD;
        g2.setColor(new java.awt.Color(0, 0, 0, dark ? 70 : 30));
        g2.fillRoundRect(6, 8, getWidth() - 12, getHeight() - 12, arc, arc);
        g2.setColor(CreativeStudioPalette.card(dark));
        g2.fillRoundRect(4, 4, getWidth() - 10, getHeight() - 12, arc, arc);
        g2.setColor(CreativeStudioPalette.border(dark));
        g2.drawRoundRect(4, 4, getWidth() - 11, getHeight() - 13, arc, arc);
        g2.dispose();
        super.paintComponent(g);
    }
}
