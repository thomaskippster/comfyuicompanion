package de.tki.comfyuicompanion.ui;

import de.tki.comfyuicompanion.service.impl.ConfigService;
import de.tki.comfyuicompanion.ui.icons.AppIcon;
import de.tki.comfyuicompanion.ui.icons.SvgIconFactory;

import java.awt.Component;
import java.awt.event.KeyEvent;

/**
 * Manages tab visibility and tab ordering within the main application window
 * based on user settings and feature toggles.
 */
public final class MainWindowTabManager {

    private MainWindowTabManager() {
        // Utility class
    }

    /**
     * Updates the main tab panel visibility and restores the previously selected tab if possible.
     *
     * @param uiComponents  the main UI components containing tab containers
     * @param configService the configuration service providing tab enablement states
     */
    public static void updateTabVisibility(MainWindowBuilder.MainWindowComponents uiComponents, ConfigService configService) {
        if (uiComponents == null || uiComponents.mainTabs == null || configService == null) {
            return;
        }
        Component selectedComp = uiComponents.mainTabs.getSelectedComponent();
        uiComponents.mainTabs.removeAll();

        addTab(uiComponents.mainTabs, "Dashboard", SvgIconFactory.get(AppIcon.DASHBOARD, 16), uiComponents.dashboardPanel);
        addTab(uiComponents.mainTabs, "Download Manager", SvgIconFactory.get(AppIcon.DOWNLOAD_MANAGER, 16), uiComponents.downloadManagerPanel);
        addTab(uiComponents.mainTabs, "Output Gallery", SvgIconFactory.get(AppIcon.GALLERY, 16), uiComponents.galleryPanel);
        if (configService.isBlueprintGalleryEnabled()) {
            addTab(uiComponents.mainTabs, "Workflow Hub", SvgIconFactory.get(AppIcon.BLUEPRINT_GALLERY, 16), uiComponents.blueprintGalleryWrapper);
        }
        if (configService.isPromptLabEnabled()) {
            addTab(uiComponents.mainTabs, "Image Lab", SvgIconFactory.get(AppIcon.IMAGE_LAB, 16), uiComponents.promptLabPanel);
        }
        if (configService.isVideoArchitectEnabled()) {
            addTab(uiComponents.mainTabs, "Video Architect (Beta)", SvgIconFactory.get(AppIcon.VIDEO_ARCHITECT, 16), uiComponents.videoArchitectWrapper);
        }
        addTab(uiComponents.mainTabs, "Settings", SvgIconFactory.get(AppIcon.SETTINGS, 16), uiComponents.settingsPanel);

        if (selectedComp != null) {
            int index = uiComponents.mainTabs.indexOfComponent(selectedComp);
            uiComponents.mainTabs.setSelectedIndex(index != -1 ? index : 0);
        }
    }

    private static void addTab(javax.swing.JTabbedPane tabs, String title, javax.swing.Icon icon, Component component) {
        if (tabs == null || component == null) {
            return;
        }
        int index = tabs.getTabCount();
        int shortcut = index + 1;
        String tip = shortcut <= 9
                ? title + "  (Alt+" + shortcut + ")"
                : title;
        tabs.addTab(title, icon, component, tip);
        if (shortcut <= 9) {
            tabs.setMnemonicAt(index, KeyEvent.VK_1 + index);
        }
    }
}
