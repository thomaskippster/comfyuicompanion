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

        /** Opens Downloads and looks for the named model. The name is not a URL. */
        default void openModelSearch(String name) {
            openDownloads();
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

        default void startComfy() {
        }

        default void generateImage(String prompt) {
        }

        default void generateVideo(String idea) {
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
            case START_COMFY -> targets.startComfy();
            case GENERATE_IMAGE -> targets.generateImage("");
            case GENERATE_VIDEO -> targets.generateVideo("");
            case NONE -> {
                // already returned
            }
        }
    }

    /**
     * Runs a turn, including a picture or video description when the action needs one.
     *
     * @param turn    what Pixel decided
     * @param targets the live window
     */
    public void run(PixelTurn turn, Targets targets) {
        PixelActionStrategies.run(turn, targets);
    }
}
