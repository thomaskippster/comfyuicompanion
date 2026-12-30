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
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import de.tki.comfyuicompanion.ui.UiKit;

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

        /** Typed line when the microphone is quiet or the user would rather write. */
        default void onAsk(String text) {
        }
    }

    private final Listener listener;
    private final CompanionCharacterView character = new CompanionCharacterView();
    private final JLabel title = new JLabel("I'm here");
    private final JTextArea message = new JTextArea("Click me if you want a hand.");
    private final javax.swing.JScrollPane messageScroll = new javax.swing.JScrollPane(message);
    private final JLabel more = new JLabel(" ");
    private final GradientButton actionButton = new GradientButton("Go");
    private final JButton laterButton = new JButton("Later");
    private final JCheckBox minimalBox = new JCheckBox("Minimal");
    private final JComboBox<String> scaleBox = new JComboBox<>(new String[]{"Small", "Normal", "Large"});
    private final JComboBox<String> sideBox = new JComboBox<>(new String[]{"Right", "Left"});
    private final JTextField askField = new JTextField();
    private final JPanel controls = new JPanel();
    private final JPanel actionRow = new JPanel();
    private final JPanel bubble = new JPanel();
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
        name.setFont(UiKit.font(Font.BOLD, 18));
        JLabel role = new JLabel("Setup companion");
        role.setFont(UiKit.font(Font.PLAIN, 12));
        JButton hide = new JButton("Hide");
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

        title.setFont(UiKit.font(Font.BOLD, 14));
        title.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        message.setColumns(18);
        message.setRows(4);
        message.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        message.setEditable(false);
        message.setLineWrap(true);
        message.setWrapStyleWord(true);
        message.setOpaque(false);
        message.setFont(UiKit.font(Font.PLAIN, 13));
        message.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
        messageScroll.setOpaque(false);
        messageScroll.getViewport().setOpaque(false);
        messageScroll.setBorder(BorderFactory.createEmptyBorder());
        messageScroll.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        messageScroll.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        messageScroll.setVerticalScrollBarPolicy(javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);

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
        buttons.setLayout(new de.tki.comfyuicompanion.ui.WrapLayout(java.awt.FlowLayout.LEFT, 6, 6));
        buttons.add(actionButton);
        buttons.add(laterButton);
        JButton talkButton = new JButton("Talk");
        talkButton.setName("companionTalk");
        talkButton.addActionListener(e -> {
            if (listener != null) {
                listener.onTalk();
            }
        });
        JButton allButton = new JButton("All tips");
        allButton.setName("companionAll");
        allButton.addActionListener(e -> {
            if (listener != null) {
                listener.onShowAll();
            }
        });
        buttons.add(talkButton);
        buttons.add(allButton);
        askField.setName("companionAsk");
        askField.setToolTipText("Type to Pixel and press Enter");
        askField.putClientProperty("JTextField.placeholderText", "Ask Pixel…");
        askField.setFont(UiKit.font(Font.PLAIN, 13));
        askField.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        askField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        askField.addActionListener(e -> submitAsk());
        JPanel buttonStack = actionRow;
        buttonStack.setOpaque(false);
        buttonStack.setLayout(new BoxLayout(buttonStack, BoxLayout.Y_AXIS));
        buttonStack.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        buttons.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        buttonStack.add(buttons);

        more.setFont(UiKit.font(Font.PLAIN, 11));

        bubble.setOpaque(false);
        bubble.setLayout(new BoxLayout(bubble, BoxLayout.Y_AXIS));
        bubble.add(title);
        bubble.add(messageScroll);
        bubble.add(Box.createVerticalStrut(4));
        bubble.add(askField);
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
        if (!overlayMode) {
            message.setPreferredSize(new Dimension(230, 78));
        }
        character.setMood(hint.mood());
        boolean hasAction = hint.action() != null && hint.action() != CompanionAction.NONE
                && hint.actionLabel() != null && !hint.actionLabel().isBlank();
        actionButton.setVisible(hasAction);
        actionButton.setText(hasAction ? hint.actionLabel() : "Go");
        laterButton.setVisible(!hint.suggestion());
        more.setText(furtherCount > 0 ? furtherCount + " more tips" : " ");
        revalidate();
        repaint();
    }

    public void presentSpeech(String heading, String line) {
        present(new CompanionHint("voice", CompanionMood.HAPPY, heading, line, "", CompanionAction.NONE, true), 0);
    }

    public void presentIdle() {
        current = null;
        title.setText("Pixel");
        fullMessage = "I'm here. Click me, or press Talk.";
        shownChars = fullMessage.length();
        message.setText(fullMessage);
        if (!overlayMode) {
            message.setPreferredSize(new Dimension(230, 78));
        }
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
        if (bubble.getParent() != null) {
            bubble.getParent().remove(bubble);
        }
        remove(character);
        bubble.removeAll();
        bubble.setLayout(new BorderLayout(0, 6));
        bubble.setBorder(BorderFactory.createEmptyBorder(4, 2, 2, 2));
        title.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        JPanel foot = new JPanel();
        foot.setOpaque(false);
        foot.setLayout(new BoxLayout(foot, BoxLayout.Y_AXIS));
        askField.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        foot.add(askField);
        foot.add(Box.createVerticalStrut(6));
        foot.add(actionRow);
        foot.add(more);
        bubble.add(title, BorderLayout.NORTH);
        bubble.add(messageScroll, BorderLayout.CENTER);
        bubble.add(foot, BorderLayout.SOUTH);
        add(bubble, BorderLayout.CENTER);
        setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        message.setOpaque(true);
        message.setRows(0);
        message.setColumns(0);
        applySpeechColors();
        revalidate();
    }

    public int bubbleHeightFor(int bubbleWidth) {
        int textWidth = Math.max(160, bubbleWidth - 28);
        message.setLineWrap(true);
        message.setWrapStyleWord(true);
        messageScroll.setPreferredSize(new Dimension(textWidth, 96));
        messageScroll.setMinimumSize(new Dimension(80, 64));
        messageScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        askField.setMaximumSize(new Dimension(textWidth, 32));
        applySpeechColors();
        return 250;
    }

    public void focusAsk() {
        askField.requestFocusInWindow();
    }

    private void submitAsk() {
        String text = askField.getText() == null ? "" : askField.getText().trim();
        if (text.isEmpty() || listener == null) {
            return;
        }
        askField.setText("");
        listener.onAsk(text);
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
        message.setCaretPosition(shownChars);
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
        askField.setForeground(text);
        askField.setCaretColor(text);
        askField.setBackground(CreativeStudioPalette.input(dark));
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

    private void applySpeechColors() {
        boolean dark = ThemeManager.isDarkMode();
        java.awt.Color ink = CreativeStudioPalette.text(dark);
        title.setForeground(ink);
        message.setForeground(ink);
        message.setCaretColor(ink);
        message.setBackground(dark ? CreativeStudioPalette.DARK_INPUT : CreativeStudioPalette.LIGHT_INPUT);
        more.setForeground(CreativeStudioPalette.textSecondary(dark));
        askField.setForeground(ink);
        askField.setBackground(dark ? CreativeStudioPalette.DARK_INPUT : CreativeStudioPalette.LIGHT_INPUT);
        askField.setCaretColor(ink);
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
