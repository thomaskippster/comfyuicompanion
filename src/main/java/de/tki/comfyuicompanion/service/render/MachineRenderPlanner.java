package de.tki.comfyuicompanion.service.render;

import de.tki.comfyuicompanion.domain.HardwareProfile;
import de.tki.comfyuicompanion.domain.HardwareTier;
import de.tki.comfyuicompanion.domain.MachineRenderPlan;

import java.util.Comparator;
import java.util.List;

/**
 * Selects the {@link IMachineRenderStrategy} that owns a detected hardware profile.
 * The chain is ordered by precedence so a CPU plan is never replaced by a GPU plan.
 */
public final class MachineRenderPlanner {

    private final List<IMachineRenderStrategy> strategies;

    /**
     * Builds the planner with the built-in CPU, entry-GPU, FastWan, and cinematic strategies.
     */
    public MachineRenderPlanner() {
        this(List.of(
                new CpuRenderStrategy(),
                new EntryGpuRenderStrategy(),
                new FastWanRenderStrategy(),
                new CinematicRenderStrategy()
        ));
    }

    /**
     * @param strategies candidate strategies, tested in precedence order
     */
    public MachineRenderPlanner(List<IMachineRenderStrategy> strategies) {
        this.strategies = List.copyOf(strategies);
    }

    /**
     * Resolves the quality plan for the profile. A null profile is treated as a CPU.
     *
     * @param profile detected hardware, or null
     * @return a complete render plan
     */
    public MachineRenderPlan resolve(HardwareProfile profile) {
        HardwareProfile effective = profile != null
                ? profile
                : new HardwareProfile("N/A", 0L, 0L, 1, false, HardwareTier.CPU_ONLY);
        return strategies.stream()
                .filter(strategy -> strategy.appliesTo(effective))
                .min(Comparator.comparingInt(IMachineRenderStrategy::precedence))
                .map(strategy -> strategy.resolve(effective))
                .orElseGet(() -> new CpuRenderStrategy().resolve(effective));
    }
}
