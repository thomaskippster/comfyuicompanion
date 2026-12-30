package de.tki.comfyuicompanion.service.companion;

/**
 * One strategy per companion action. The router stays the facade.
 */
public final class PixelActionStrategies {

    private PixelActionStrategies() {
    }

    /**
     * Runs the action on the given window, including a prompt or model name when the turn has one.
     *
     * @param turn    what Pixel decided
     * @param targets the live window
     */
    public static void run(PixelTurn turn, CompanionActionRouter.Targets targets) {
        if (turn == null || targets == null || turn.action() == null || turn.action() == CompanionAction.NONE) {
            return;
        }
        switch (turn.action()) {
            case GENERATE_IMAGE -> targets.generateImage(turn.detail());
            case GENERATE_VIDEO -> targets.generateVideo(turn.detail());
            case START_COMFY -> targets.startComfy();
            case OPEN_DOWNLOADS -> {
                if (turn.detail().isBlank()) {
                    targets.openDownloads();
                } else {
                    targets.openModelSearch(turn.detail());
                }
            }
            case OPEN_SETTINGS -> targets.openSettings();
            case OPEN_PATHS -> targets.openPaths();
            case SCAN_COMFY -> targets.scanComfy();
            case INSTALL_BRIDGE -> targets.installBridge();
            case OPEN_API_KEYS -> targets.openApiKeys();
            case OPEN_VIDEO_SETUP -> targets.openVideoSetup();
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
                // nothing to drive
            }
        }
    }
}
