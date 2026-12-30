package de.tki.comfyuicompanion.service.render;

import de.tki.comfyuicompanion.domain.HardwareProfile;
import de.tki.comfyuicompanion.domain.MachineRenderPlan;

/**
 * Strategy that produces a {@link MachineRenderPlan} for one class of machine.
 * Implementations are exclusive: the planner keeps the match with the lowest precedence.
 */
public interface IMachineRenderStrategy {

    /**
     * Selection order. Smaller values are tried first.
     *
     * @return precedence, typically 10, 20, 30, or 40
     */
    int precedence();

    /**
     * @param profile detected hardware, never null when the planner calls this method
     * @return true when this strategy owns the profile
     */
    boolean appliesTo(HardwareProfile profile);

    /**
     * @param profile detected hardware
     * @return the quality plan for that machine
     */
    MachineRenderPlan resolve(HardwareProfile profile);
}
