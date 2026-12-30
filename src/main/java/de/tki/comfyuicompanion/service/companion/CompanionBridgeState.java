package de.tki.comfyuicompanion.service.companion;

/**
 * Installed ComfyUI bridge extension, judged from files on disk.
 * An extension whose browser script does not send a Bearer token is the old bridge
 * that receives HTTP 401 from the loopback API.
 */
public enum CompanionBridgeState {
    MISSING,
    OUTDATED,
    CURRENT,
    NOT_APPLICABLE
}
