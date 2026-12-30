package de.tki.comfyuicompanion.ui.workflow;



import com.formdev.flatlaf.FlatClientProperties;

import de.tki.comfyuicompanion.domain.WorkflowDescriptor;

import de.tki.comfyuicompanion.domain.WorkflowSourceType;

import de.tki.comfyuicompanion.ui.ThemeManager;

import de.tki.comfyuicompanion.ui.icons.AppIcon;

import de.tki.comfyuicompanion.ui.icons.SvgIconFactory;
import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;

import de.tki.comfyuicompanion.util.WorkflowImageLoader;

import org.slf4j.Logger;

import org.slf4j.LoggerFactory;



import javax.swing.AbstractButton;

import javax.swing.BorderFactory;

import javax.swing.Box;

import javax.swing.BoxLayout;

import javax.swing.ImageIcon;

import javax.swing.JButton;

import javax.swing.JLabel;

import javax.swing.JPanel;

import javax.swing.SwingConstants;

import javax.swing.SwingUtilities;

import java.awt.BorderLayout;

import java.awt.Color;

import java.awt.Component;

import java.awt.Container;

import java.awt.Cursor;

import java.awt.Dimension;

import java.awt.FlowLayout;

import java.awt.Font;

import java.awt.Graphics;

import java.awt.Graphics2D;

import java.awt.GridLayout;

import java.awt.Image;

import java.awt.Point;

import java.awt.RenderingHints;

import java.awt.Window;

import java.awt.event.MouseAdapter;

import java.awt.event.MouseEvent;

import java.awt.image.BufferedImage;

import java.time.Duration;

import java.util.Map;

import java.util.concurrent.ConcurrentHashMap;

import java.util.function.BiConsumer;

import java.util.function.Consumer;
import de.tki.comfyuicompanion.ui.UiKit;



/**

 * Enterprise unified UI Card Builder generating consistent, flicker-free interactive cards

 * for workflows across all provider ecosystems (ComfyUI Blueprints, Civitai, HuggingFace, My Vault).

 *

 * @author Senior Java Developer

 */

public final class UnifiedWorkflowCardBuilder {



    private static final Logger log = LoggerFactory.getLogger(UnifiedWorkflowCardBuilder.class);



    private static final int CARD_WIDTH = 220;

    private static final int CARD_HEIGHT = 280;

    private static final int THUMBNAIL_HEIGHT = 140;



    private static Color gallerySurface() {
        return de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette.background(ThemeManager.isDarkMode());
    }

    private static Color cardBg(boolean hovered) {
        boolean dark = ThemeManager.isDarkMode();
        return hovered
                ? de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette.hover(dark)
                : de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette.card(dark);
    }

    private static Color cardBorder(boolean hovered) {
        return hovered
                ? de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette.ACCENT_PURPLE
                : de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette.border(ThemeManager.isDarkMode());
    }

    private static String secondaryButtonStyle(boolean dark) {
        return dark
                ? "arc: 6; background: #141726; foreground: #F4F1FF; hoverBackground: #1C2136; hoverForeground: #F4F1FF; borderColor: #24283A"
                : "arc: 6; background: #FFFFFF; foreground: #1A1430; hoverBackground: #F3EEFF; hoverForeground: #1A1430; borderColor: #E4DCF7";
    }

    private static String removeButtonStyle(boolean dark) {
        return dark
                ? "arc: 6; background: #141726; hoverBackground: #B91C1C; hoverForeground: #FFFFFF; borderColor: #24283A"
                : "arc: 6; background: #FFFFFF; hoverBackground: #FEE2E2; hoverForeground: #B91C1C; borderColor: #E4DCF7";
    }



    private static final Map<String, Image> THUMBNAIL_CACHE = new ConcurrentHashMap<>();
    private static final java.util.concurrent.Semaphore THUMBNAIL_SEMAPHORE = new java.util.concurrent.Semaphore(6);



    private UnifiedWorkflowCardBuilder() {

        // Factory utility class

    }



    public static JPanel buildCard(

            WorkflowDescriptor descriptor,

            Consumer<WorkflowDescriptor> onOpenDetails,

            Consumer<WorkflowDescriptor> onDownloadMissing

    ) {

        return buildCard(descriptor, onOpenDetails, onDownloadMissing, null, null);

    }



    public static JPanel buildCard(

            WorkflowDescriptor descriptor,

            Consumer<WorkflowDescriptor> onOpenDetails,

            Consumer<WorkflowDescriptor> onDownloadMissing,

            Consumer<WorkflowDescriptor> onRemove

    ) {

        return buildCard(descriptor, onOpenDetails, onDownloadMissing, onRemove, null);

    }



    public static JPanel buildCard(

            WorkflowDescriptor descriptor,

            Consumer<WorkflowDescriptor> onOpenDetails,

            Consumer<WorkflowDescriptor> onDownloadMissing,

            Consumer<WorkflowDescriptor> onRemove,

            BiConsumer<WorkflowDescriptor, Window> onPreviewVideo

    ) {

        CardPanel card = new CardPanel();

        card.setPreferredSize(new Dimension(CARD_WIDTH, CARD_HEIGHT));

        card.setMinimumSize(new Dimension(CARD_WIDTH, CARD_HEIGHT));

        card.setMaximumSize(new Dimension(CARD_WIDTH, CARD_HEIGHT));

        card.setBorder(BorderFactory.createEmptyBorder(7, 7, 7, 7));

        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));



        JPanel thumbContainer = buildThumbnailContainer(descriptor);

        card.add(thumbContainer, BorderLayout.NORTH);



        JPanel infoContainer = buildInfoContainer(descriptor);

        card.add(infoContainer, BorderLayout.CENTER);



        JPanel actionContainer = buildActionContainer(descriptor, onOpenDetails, onDownloadMissing, onRemove, onPreviewVideo);

        card.add(actionContainer, BorderLayout.SOUTH);



        MouseAdapter unifiedMouseHandler = new MouseAdapter() {

            @Override

            public void mouseEntered(MouseEvent e) {

                card.setHovered(true);

            }



            @Override

            public void mouseExited(MouseEvent e) {

                Point p = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), card);

                if (p.x < 0 || p.y < 0 || p.x >= card.getWidth() || p.y >= card.getHeight()) {

                    card.setHovered(false);

                }

            }



            @Override

            public void mouseClicked(MouseEvent e) {

                if (e.getComponent() instanceof AbstractButton) {

                    return;

                }

                if (e.getClickCount() == 2 && onPreviewVideo != null && isVideoWorkflow(descriptor)) {

                    onPreviewVideo.accept(descriptor, SwingUtilities.getWindowAncestor(card));

                } else if (onOpenDetails != null) {

                    onOpenDetails.accept(descriptor);

                }

            }

        };



        installHoverAndClickListeners(card, unifiedMouseHandler);

        return card;

    }



    private static void installHoverAndClickListeners(Component comp, MouseAdapter adapter) {

        comp.addMouseListener(adapter);

        if (comp instanceof Container container) {

            for (Component child : container.getComponents()) {

                installHoverAndClickListeners(child, adapter);

            }

        }

    }



    private static JPanel buildThumbnailContainer(WorkflowDescriptor descriptor) {
        JPanel container = new JPanel(new BorderLayout()) {
            @Override
            public void updateUI() {
                super.updateUI();
                setBackground(de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette.input(ThemeManager.isDarkMode()));
            }
        };
        container.setPreferredSize(new Dimension(CARD_WIDTH - 14, THUMBNAIL_HEIGHT));
        container.setBackground(de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette.input(ThemeManager.isDarkMode()));
        container.setOpaque(true);



        JLabel imgLabel = new JLabel("", SwingConstants.CENTER);

        imgLabel.setHorizontalAlignment(SwingConstants.CENTER);

        container.add(imgLabel, BorderLayout.CENTER);



        JPanel topBar = new JPanel(new BorderLayout());

        topBar.setOpaque(false);

        topBar.setBorder(BorderFactory.createEmptyBorder(4, 4, 0, 4));



        WorkflowSourceType src = descriptor.sourceType();

        JLabel srcBadge = createPillLabel(" " + src.getDisplayName() + " ", src.getBadgeColor(), Color.WHITE);

        topBar.add(srcBadge, BorderLayout.WEST);



        if (isVideoWorkflow(descriptor)) {
            JLabel vidBadge = new JLabel(" Video ", SvgIconFactory.get(AppIcon.SUGGEST, 10), SwingConstants.RIGHT) {
                @Override
                public void updateUI() {
                    super.updateUI();
                    setForeground(de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette.accentLink(ThemeManager.isDarkMode()));
                }
            };
            vidBadge.setFont(UiKit.font(Font.BOLD, 10));
            vidBadge.setForeground(de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette.accentLink(ThemeManager.isDarkMode()));
            topBar.add(vidBadge, BorderLayout.EAST);
        }



        container.add(topBar, BorderLayout.NORTH);

        loadThumbnailAsync(descriptor.previewPathOrUrl(), imgLabel);

        return container;

    }



    private static void loadThumbnailAsync(String pathOrUrl, JLabel targetLabel) {

        if (pathOrUrl == null || pathOrUrl.isBlank()) {

            targetLabel.setIcon(SvgIconFactory.get(AppIcon.BLUEPRINT_GALLERY, 36));

            return;

        }



        Image cached = THUMBNAIL_CACHE.get(pathOrUrl);

        if (cached != null) {

            targetLabel.setIcon(new ImageIcon(cached));

            return;

        }



        targetLabel.setIcon(SvgIconFactory.get(AppIcon.BLUEPRINT_GALLERY, 32));



        Thread.ofVirtual().name("unified-card-thumb").start(() -> {
            boolean acquired = false;
            try {
                THUMBNAIL_SEMAPHORE.acquire();
                acquired = true;
                Image alreadyCached = THUMBNAIL_CACHE.get(pathOrUrl);
                if (alreadyCached != null) {
                    SwingUtilities.invokeLater(() -> targetLabel.setIcon(new ImageIcon(alreadyCached)));
                    return;
                }
                BufferedImage bImg = WorkflowImageLoader.loadOrFetchCached(pathOrUrl, Duration.ofSeconds(10));
                if (bImg != null) {
                    Image scaled = scaleToFit(bImg, CARD_WIDTH - 14, THUMBNAIL_HEIGHT);
                    bImg.flush();
                    THUMBNAIL_CACHE.put(pathOrUrl, scaled);
                    SwingUtilities.invokeLater(() -> targetLabel.setIcon(new ImageIcon(scaled)));
                }
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            } catch (Exception ex) {
                log.debug("Failed loading thumbnail for {}: {}", pathOrUrl, ex.getMessage());
            } finally {
                if (acquired) {
                    THUMBNAIL_SEMAPHORE.release();
                }
            }
        });

    }



    private static JPanel buildInfoContainer(WorkflowDescriptor descriptor) {

        JPanel info = new JPanel();

        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));

        info.setOpaque(false);

        info.setBorder(BorderFactory.createEmptyBorder(6, 4, 4, 4));



        JLabel lblTitle = new JLabel(descriptor.title()) {

            @Override

            public void updateUI() {

                super.updateUI();

                setForeground(de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette.text(ThemeManager.isDarkMode()));

            }

        };

        lblTitle.setFont(UiKit.font(Font.BOLD, 12));

        lblTitle.setForeground(de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette.text(ThemeManager.isDarkMode()));

        info.add(lblTitle);



        info.add(Box.createVerticalStrut(2));



        String sub = !descriptor.architecture().equals("Unknown")

                ? descriptor.architecture()

                : descriptor.category();

        JLabel lblSub = new JLabel(sub) {

            @Override

            public void updateUI() {

                super.updateUI();

                setForeground(de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette.textSecondary(ThemeManager.isDarkMode()));

            }

        };

        lblSub.setFont(UiKit.font(Font.PLAIN, 11));

        lblSub.setForeground(de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette.textSecondary(ThemeManager.isDarkMode()));

        info.add(lblSub);



        info.add(Box.createVerticalStrut(4));



        JPanel statusRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));

        statusRow.setOpaque(false);



        String dlStatus = descriptor.extendedAttributes().get("downloadStatus");

        if (dlStatus != null && !dlStatus.isBlank()) {

            statusRow.add(createPillLabel(" " + dlStatus + " ",
                    de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette.ACCENT_BUTTON,
                    Color.WHITE));

        } else if (descriptor.isReadyToExecute()) {

            statusRow.add(createPillLabel(" Ready ", CreativeStudioPalette.PILL_READY_BG, CreativeStudioPalette.PILL_READY_FG));

        } else {

            statusRow.add(createPillLabel(" Missing (" + descriptor.missingModelsCount() + ") ", CreativeStudioPalette.PILL_MISSING_BG, CreativeStudioPalette.PILL_MISSING_FG));

        }



        String statsSnippet = resolveStatsSnippet(descriptor);

        if (!statsSnippet.isEmpty()) {

            JLabel lblStats = new JLabel(statsSnippet);

            lblStats.setFont(UiKit.font(Font.PLAIN, 10));

            lblStats.setForeground(de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette.textSecondary(ThemeManager.isDarkMode()));

            statusRow.add(lblStats);

        }



        info.add(statusRow);

        return info;

    }



    private static JPanel buildActionContainer(

            WorkflowDescriptor descriptor,

            Consumer<WorkflowDescriptor> onOpenDetails,

            Consumer<WorkflowDescriptor> onDownloadMissing,

            Consumer<WorkflowDescriptor> onRemove,

            BiConsumer<WorkflowDescriptor, Window> onPreviewVideo

    ) {

        JPanel actions = new JPanel(new BorderLayout(4, 0));

        actions.setOpaque(false);

        actions.setBorder(BorderFactory.createEmptyBorder(4, 2, 2, 2));



        JButton btnDetails = new JButton("Details", SvgIconFactory.get(AppIcon.FILE_TEXT, 12)) {

            @Override

            public void updateUI() {

                super.updateUI();

                boolean dark = ThemeManager.isDarkMode();

                putClientProperty(FlatClientProperties.STYLE, secondaryButtonStyle(dark));

            }

        };

        btnDetails.setFont(UiKit.font(Font.PLAIN, 10));

        btnDetails.setFocusable(false);

        btnDetails.setFocusPainted(false);

        btnDetails.putClientProperty(FlatClientProperties.STYLE, secondaryButtonStyle(ThemeManager.isDarkMode()));

        btnDetails.addActionListener(e -> {

            if (onOpenDetails != null) onOpenDetails.accept(descriptor);

        });



        if (descriptor.sourceType() == WorkflowSourceType.VAULT && !descriptor.isReadyToExecute() && onDownloadMissing != null) {

            JButton btnDownload = new JButton("Get (" + descriptor.missingModelsCount() + ")", SvgIconFactory.get(AppIcon.DOWNLOAD, 11));

            btnDownload.setFont(UiKit.font(Font.BOLD, 10));

            btnDownload.setFocusable(false);

            btnDownload.setFocusPainted(false);

            btnDownload.setToolTipText("Download " + descriptor.missingModelsCount() + " missing model(s)");

            btnDownload.putClientProperty(FlatClientProperties.STYLE,

                    "arc: 6; background: #d97706; foreground: #ffffff; hoverBackground: #f59e0b; hoverForeground: #ffffff; borderColor: #b45309");

            btnDownload.addActionListener(e -> onDownloadMissing.accept(descriptor));



            JPanel centerButtons = new JPanel(new GridLayout(1, 2, 4, 0));

            centerButtons.setOpaque(false);

            centerButtons.add(btnDetails);

            centerButtons.add(btnDownload);

            actions.add(centerButtons, BorderLayout.CENTER);

        } else {

            actions.add(btnDetails, BorderLayout.CENTER);

        }



        if (isVideoWorkflow(descriptor) && onPreviewVideo != null) {
            JButton btnPlay = new JButton(SvgIconFactory.get(AppIcon.SUGGEST, 12)) {
                @Override
                public void updateUI() {
                    super.updateUI();
                    boolean dark = ThemeManager.isDarkMode();
                    putClientProperty(FlatClientProperties.STYLE, secondaryButtonStyle(dark));
                }
            };
            btnPlay.setFocusable(false);
            btnPlay.setFocusPainted(false);
            btnPlay.putClientProperty(FlatClientProperties.STYLE, secondaryButtonStyle(ThemeManager.isDarkMode()));
            btnPlay.setToolTipText("Play Video Preview");
            btnPlay.addActionListener(e -> onPreviewVideo.accept(descriptor, SwingUtilities.getWindowAncestor(btnPlay)));
            actions.add(btnPlay, BorderLayout.WEST);
        }

        if (descriptor.sourceType() == WorkflowSourceType.VAULT && onRemove != null) {
            JButton btnRemove = new JButton(SvgIconFactory.get(AppIcon.TRASH, 12)) {
                @Override
                public void updateUI() {
                    super.updateUI();
                    boolean dark = ThemeManager.isDarkMode();
                    putClientProperty(FlatClientProperties.STYLE, removeButtonStyle(dark));
                }
            };
            btnRemove.setFocusable(false);
            btnRemove.setFocusPainted(false);
            btnRemove.setPreferredSize(new Dimension(28, 24));
            btnRemove.putClientProperty(FlatClientProperties.STYLE, removeButtonStyle(ThemeManager.isDarkMode()));
            btnRemove.setToolTipText("Remove from My Vault");
            btnRemove.addActionListener(e -> onRemove.accept(descriptor));
            actions.add(btnRemove, BorderLayout.EAST);
        }



        return actions;

    }



    private static JLabel createPillLabel(String text, Color bg, Color fg) {

        JLabel lbl = new JLabel(text) {

            @Override

            protected void paintComponent(Graphics g) {

                Graphics2D g2 = (Graphics2D) g.create();

                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                g2.setColor(bg);

                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);

                g2.dispose();

                super.paintComponent(g);

            }

        };

        lbl.setFont(UiKit.font(Font.BOLD, 10));

        lbl.setForeground(fg);

        lbl.setOpaque(false);

        return lbl;

    }



    private static boolean isVideoWorkflow(WorkflowDescriptor descriptor) {

        String path = descriptor.previewPathOrUrl() != null ? descriptor.previewPathOrUrl().toLowerCase() : "";

        String cat = descriptor.category() != null ? descriptor.category().toLowerCase() : "";

        return path.endsWith(".mp4") || path.endsWith(".webm") || path.endsWith(".mov") || cat.contains("video");

    }



    private static String resolveStatsSnippet(WorkflowDescriptor descriptor) {

        Map<String, String> attrs = descriptor.extendedAttributes();

        if (attrs.containsKey("rating") && attrs.containsKey("downloads")) {

            return attrs.get("rating") + " (" + attrs.get("downloads") + ")";

        } else if (attrs.containsKey("likes")) {

            return attrs.get("likes") + " likes";

        }

        return "";

    }



    private static Image scaleToFit(BufferedImage src, int targetWidth, int targetHeight) {

        double srcRatio = (double) src.getWidth() / Math.max(1, src.getHeight());

        double targetRatio = (double) targetWidth / Math.max(1, targetHeight);



        int finalWidth, finalHeight;

        if (srcRatio > targetRatio) {

            finalWidth = targetWidth;

            finalHeight = (int) (targetWidth / srcRatio);

        } else {

            finalHeight = targetHeight;

            finalWidth = (int) (targetHeight * srcRatio);

        }



        BufferedImage resized = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_ARGB);

        Graphics2D g2 = resized.createGraphics();

        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);



        int x = (targetWidth - finalWidth) / 2;

        int y = (targetHeight - finalHeight) / 2;

        g2.drawImage(src, x, y, finalWidth, finalHeight, null);

        g2.dispose();



        return resized;

    }



    /**

     * Self-contained opaque card panel painting its own anti-aliased rounded background and border

     * without triggering layout revalidation or parent repaint cascades on hover transitions.

     */

    private static final class CardPanel extends JPanel {

        private boolean hovered = false;



        CardPanel() {

            super(new BorderLayout(0, 0));

            setOpaque(true);

        }



        void setHovered(boolean value) {

            if (this.hovered != value) {

                this.hovered = value;

                repaint();

            }

        }



        @Override

        public void updateUI() {

            super.updateUI();

            repaint();

        }



        @Override

        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();

            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);



            int w = getWidth();

            int h = getHeight();



            Color surfaceBg = gallerySurface();

            Color cardBg = cardBg(hovered);

            Color cardBorder = cardBorder(hovered);



            g2.setColor(surfaceBg);

            g2.fillRect(0, 0, w, h);



            g2.setColor(cardBg);

            g2.fillRoundRect(0, 0, w - 1, h - 1, 12, 12);



            g2.setColor(cardBorder);

            g2.drawRoundRect(0, 0, w - 1, h - 1, 12, 12);



            g2.dispose();

        }

    }

}

