package de.tki.comfyuicompanion.service.companion;

/**
 * One spoken reply plus an optional jump into the companion window.
 */
public record PixelTurn(String spoken, CompanionAction action, String detail) {

    public PixelTurn(String spoken, CompanionAction action) {
        this(spoken, action, "");
    }

    public PixelTurn {
        spoken = spoken == null ? "" : spoken;
        action = action == null ? CompanionAction.NONE : action;
        detail = detail == null ? "" : detail.trim();
    }
}
