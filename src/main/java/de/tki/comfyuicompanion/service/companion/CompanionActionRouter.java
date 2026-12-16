package de.tki.comfyuicompanion.service.companion;

/**
 * Maps a hint action onto the screens the main window already knows.
 */
public final class CompanionActionRouter {

    public interface Targets {
        void openSettings();

        void openPaths();

        void scanComfy();

        void installBridge();

        void openApiKeys();

        void openVideoSetup();

        void openDownloads();

        default void openImageLab() {
        }

        default void openVideoTab() {
        }

        default void openWorkflowHub() {
        }

        default void openDashboard() {
        }

        default void openGallery() {
        }

        default void openUpdates() {
        }

        default void openSnapshots() {
        }

        default void openStorage() {
        }

        default void openModelUpdates() {
        }
    }

    public void run(CompanionAction action, Targets targets) {
        if (action == null || targets == null || action == CompanionAction.NONE) {
            return;
        }
        switch (action) {
            case OPEN_SETTINGS -> targets.openSettings();
            case OPEN_PATHS -> targets.openPaths();
            case SCAN_COMFY -> targets.scanComfy();
            case INSTALL_BRIDGE -> targets.installBridge();
            case OPEN_API_KEYS -> targets.openApiKeys();
            case OPEN_VIDEO_SETUP -> targets.openVideoSetup();
            case OPEN_DOWNLOADS -> targets.openDownloads();
            case OPEN_IMAGE_LAB -> targets.openImageLab();
            case OPEN_VIDEO_TAB -> targets.openVideoTab();
            case OPEN_WORKFLOW_HUB -> targets.openWorkflowHub();
            case OPEN_DASHBOARD -> targets.openDashboard();
            case OPEN_GALLERY -> targets.openGallery();
            case OPEN_UPDATES -> targets.openUpdates();
            case OPEN_SNAPSHOTS -> targets.openSnapshots();
            case OPEN_STORAGE -> targets.openStorage();
            case OPEN_MODEL_UPDATES -> targets.openModelUpdates();
            case NONE -> {
                // already returned
            }
        }
    }
}
