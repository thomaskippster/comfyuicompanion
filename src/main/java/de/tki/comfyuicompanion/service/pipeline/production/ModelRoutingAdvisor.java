package de.tki.comfyuicompanion.service.pipeline.production;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Picks a local ComfyUI recipe and writes down why.
 * <p>
 * The score uses three local signals: hardware fit (40), preset fit (40), and
 * start-image continuity (20). A model the user already chose is kept when it fits.
 */
public final class ModelRoutingAdvisor {

    private static final double ASSUMED_VRAM_GB = 12.0;

    private static final List<LocalRecipe> RECIPES = List.of(
            new LocalRecipe("wan-2.2-fastwan-5b", "FastWan 5B", "FastWan 5B (Wan 2.2 - 16GB VRAM)",
                    12, 10, 3.0, 36, 28, 30, 34, false),
            new LocalRecipe("wan-2.2", "Wan 2.2", "Text to Video (Wan 2.2)",
                    16, 18, 8.0, 40, 24, 26, 30, false),
            new LocalRecipe("wan-2.1-i2v", "Wan 2.1", "Image to Video (Wan 2.1)",
                    8, 10, 6.0, 30, 26, 22, 32, true),
            new LocalRecipe("ltx-video", "LTX-Video", "Text to Video (LTX-Video 0.9.5)",
                    8, 8, 4.0, 22, 36, 28, 30, false),
            new LocalRecipe("hunyuan-video", "Hunyuan", "Text to Video (Hunyuan Video 1.5)",
                    20, 22, 12.0, 38, 18, 20, 24, false),
            new LocalRecipe("image-fallback", "Still images", "Image Diffusion Fallback (Flux / SDXL)",
                    0, 6, 1.2, 8, 20, 14, 12, false));

    private ModelRoutingAdvisor() {
    }

    public static RoutingDecision route(ProductionPipelinePreset preset, String requestedDisplayName,
                                        Double vramGib, boolean startImagePresent) {
        ProductionPipelinePreset active = preset == null ? ProductionPipelinePreset.CINEMATIC : preset;
        boolean assumed = vramGib == null;
        double vram = assumed ? ASSUMED_VRAM_GB : Math.max(0, vramGib);
        List<Scored> scored = score(active, vram, startImagePresent);
        LocalRecipe requested = match(requestedDisplayName);
        Scored bestFit = scored.stream().filter(item -> item.hardware == 40).findFirst().orElse(scored.get(scored.size() - 1));

        if (requested == null && requestedDisplayName != null && !requestedDisplayName.isBlank()) {
            return custom(requestedDisplayName.trim(), vram, assumed, bestFit);
        }
        if (requested != null) {
            Scored selected = find(scored, requested);
            if (selected.hardware == 40) {
                return keep(active, selected, scored, assumed, vram);
            }
            return fallback(requested, bestFit, assumed, vram);
        }
        return automatic(active, bestFit, scored, assumed, vram);
    }

    private static RoutingDecision keep(ProductionPipelinePreset preset, Scored selected, List<Scored> scored,
                                        boolean assumed, double vram) {
        Scored best = scored.get(0);
        String fallback = best.recipe.id.equals(selected.recipe.id) ? nextFit(scored, selected) : best.recipe.displayName;
        StringBuilder reason = new StringBuilder();
        reason.append("Keeping ").append(selected.recipe.displayName).append(". ");
        reason.append(scores(selected));
        reason.append(" Preset: ").append(preset.label()).append('.');
        if (best.total >= selected.total + 12 && !best.recipe.id.equals(selected.recipe.id)) {
            reason.append(' ').append(best.recipe.shortName)
                    .append(" scores higher for this preset and stays the fallback.");
        }
        if (assumed) {
            reason.append(" VRAM was not measured, so 12 GB is assumed.");
        }
        return new RoutingDecision(selected.recipe.id, selected.recipe.displayName, selected.recipe.shortName,
                reason.toString(), fallback, selected.recipe.workingVramGb, selected.recipe.minutesPerScene,
                false, assumed);
    }

    private static RoutingDecision fallback(LocalRecipe requested, Scored bestFit, boolean assumed, double vram) {
        String reason = requested.displayName + " needs about " + (int) requested.minVramGb
                + " GB. Available VRAM is " + formatGb(vram) + " GB, so the run uses "
                + bestFit.recipe.shortName + " instead. " + scores(bestFit);
        if (assumed) {
            reason = reason + " VRAM was not measured, so 12 GB is assumed.";
        }
        return new RoutingDecision(bestFit.recipe.id, bestFit.recipe.displayName, bestFit.recipe.shortName,
                reason, requested.displayName, bestFit.recipe.workingVramGb, bestFit.recipe.minutesPerScene,
                true, assumed);
    }

    private static RoutingDecision automatic(ProductionPipelinePreset preset, Scored bestFit, List<Scored> scored,
                                             boolean assumed, double vram) {
        String reason = "No model was locked. " + bestFit.recipe.shortName + " is the best local fit for "
                + preset.label() + " at " + formatGb(vram) + " GB. " + scores(bestFit);
        if (assumed) {
            reason = reason + " VRAM was not measured, so 12 GB is assumed.";
        }
        return new RoutingDecision(bestFit.recipe.id, bestFit.recipe.displayName, bestFit.recipe.shortName,
                reason, nextFit(scored, bestFit), bestFit.recipe.workingVramGb, bestFit.recipe.minutesPerScene,
                false, assumed);
    }

    private static RoutingDecision custom(String requested, double vram, boolean assumed, Scored bestFit) {
        if (vram < 8.0) {
            String reason = "The selected blueprint is not a built-in recipe and the machine has "
                    + formatGb(vram) + " GB, so the run uses " + bestFit.recipe.shortName + " instead.";
            return new RoutingDecision(bestFit.recipe.id, bestFit.recipe.displayName, bestFit.recipe.shortName,
                    reason, requested, bestFit.recipe.workingVramGb, bestFit.recipe.minutesPerScene, true, assumed);
        }
        String shortName = requested.length() > 28 ? requested.substring(0, 28) : requested;
        String reason = "The selected blueprint is not in the built-in recipe list, so it is kept. "
                + "The estimate assumes a mid-size local model around 12 GB and 6 minutes per scene.";
        if (assumed) {
            reason = reason + " VRAM was not measured, so 12 GB is assumed.";
        }
        return new RoutingDecision("custom", requested, shortName, reason, bestFit.recipe.displayName,
                12, 6, false, assumed);
    }

    private static List<Scored> score(ProductionPipelinePreset preset, double vram, boolean startImage) {
        List<Scored> scored = new ArrayList<>();
        for (LocalRecipe recipe : RECIPES) {
            int hardware = vram + 0.05 >= recipe.minVramGb ? 40 : 0;
            int continuity;
            if (startImage) {
                continuity = recipe.imageToVideo ? 20 : 6;
            } else {
                continuity = recipe.imageToVideo ? 4 : 10;
            }
            int fit = presetFit(recipe, preset);
            scored.add(new Scored(recipe, hardware, fit, continuity, hardware + fit + continuity));
        }
        scored.sort(Comparator.comparingInt(Scored::total).reversed()
                .thenComparing(item -> item.recipe.shortName));
        return scored;
    }

    private static int presetFit(LocalRecipe recipe, ProductionPipelinePreset preset) {
        return switch (preset) {
            case CINEMATIC -> recipe.cinematic;
            case ANIMATED_EXPLAINER -> recipe.explainer;
            case DOCUMENTARY_MONTAGE -> recipe.documentary;
            case PRODUCT_TEASER -> recipe.teaser;
        };
    }

    private static Scored find(List<Scored> scored, LocalRecipe recipe) {
        for (Scored item : scored) {
            if (item.recipe.id.equals(recipe.id)) {
                return item;
            }
        }
        return scored.get(scored.size() - 1);
    }

    private static String nextFit(List<Scored> scored, Scored selected) {
        for (Scored item : scored) {
            if (item.hardware == 40 && !item.recipe.id.equals(selected.recipe.id)) {
                return item.recipe.displayName;
            }
        }
        return "Image Diffusion Fallback (Flux / SDXL)";
    }

    private static String scores(Scored item) {
        return "Hardware " + item.hardware + "/40, preset " + item.preset + "/40, continuity " + item.continuity + "/20.";
    }

    private static String formatGb(double vram) {
        return String.format(Locale.US, "%.1f", vram);
    }

    private static LocalRecipe match(String requested) {
        if (requested == null || requested.isBlank()) {
            return null;
        }
        String clean = requested.trim();
        for (LocalRecipe recipe : RECIPES) {
            if (recipe.displayName.equalsIgnoreCase(clean)
                    || recipe.id.equalsIgnoreCase(clean)
                    || recipe.shortName.equalsIgnoreCase(clean)) {
                return recipe;
            }
        }
        String lower = clean.toLowerCase(Locale.ROOT);
        LocalRecipe best = null;
        for (LocalRecipe recipe : RECIPES) {
            if (lower.contains(recipe.shortName.toLowerCase(Locale.ROOT))
                    && (best == null || recipe.shortName.length() > best.shortName.length())) {
                best = recipe;
            }
        }
        return best;
    }

    private record LocalRecipe(String id, String shortName, String displayName, double minVramGb,
                               double workingVramGb, double minutesPerScene, int cinematic, int explainer,
                               int documentary, int teaser, boolean imageToVideo) {
    }

    private record Scored(LocalRecipe recipe, int hardware, int preset, int continuity, int total) {
    }

    /**
     * @param modelId stable id, or {@code custom}
     * @param displayName name to show and to keep in the model combo when it was kept
     * @param shortName compact name for the one-line summary
     * @param reason plain-language routing note
     * @param fallbackDisplayName recipe used when this choice cannot run
     * @param estimatedVramGb expected working set
     * @param minutesPerScene rough local render time per scene
     * @param usedFallback true when the requested model was replaced
     * @param vramAssumed true when VRAM was not measured
     */
    public record RoutingDecision(String modelId, String displayName, String shortName, String reason,
                                  String fallbackDisplayName, double estimatedVramGb, double minutesPerScene,
                                  boolean usedFallback, boolean vramAssumed) {
    }
}
