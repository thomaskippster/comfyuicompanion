package de.tki.comfyuicompanion.service.pipeline.production;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Inspectable state of one production run. The checkpoint store persists this document.
 */
public final class ProductionManifest {

    public static final int SCHEMA_VERSION = 1;

    private final String runId;
    private final String idea;
    private final ProductionPipelinePreset preset;
    private final int width;
    private final int height;
    private final long createdAt;
    private long updatedAt;
    private final Map<ProductionStage, StageRecord> stages = new EnumMap<>(ProductionStage.class);
    private final List<AssetRecord> assets = new ArrayList<>();
    private final List<DecisionRecord> decisions = new ArrayList<>();
    private final List<String> conceptLines = new ArrayList<>();
    private int composeAttempts;
    private String reviewVerdict = "";
    private String reviewSummary = "";
    private String referencePath = "";

    public ProductionManifest(String runId, String idea, ProductionPipelinePreset preset, int width, int height, long createdAt) {
        this.runId = runId;
        this.idea = idea == null ? "" : idea;
        this.preset = preset == null ? ProductionPipelinePreset.CINEMATIC : preset;
        this.width = width;
        this.height = height;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
        for (ProductionStage stage : ProductionStage.values()) {
            stages.put(stage, new StageRecord(StageStatus.PENDING, "", createdAt));
        }
    }

    public String runId() {
        return runId;
    }

    public String idea() {
        return idea;
    }

    public ProductionPipelinePreset preset() {
        return preset;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public long createdAt() {
        return createdAt;
    }

    public long updatedAt() {
        return updatedAt;
    }

    public int composeAttempts() {
        return composeAttempts;
    }

    public void setComposeAttempts(int composeAttempts) {
        this.composeAttempts = Math.max(0, composeAttempts);
        touch();
    }

    public String reviewVerdict() {
        return reviewVerdict;
    }

    public String reviewSummary() {
        return reviewSummary;
    }

    public String referencePath() {
        return referencePath;
    }

    public void setReferencePath(String referencePath) {
        this.referencePath = referencePath == null ? "" : referencePath;
        touch();
    }

    public Map<ProductionStage, StageRecord> stages() {
        return stages;
    }

    public List<AssetRecord> assets() {
        return assets;
    }

    public List<DecisionRecord> decisions() {
        return decisions;
    }

    public List<String> conceptLines() {
        return conceptLines;
    }

    public void replaceConceptLines(List<String> lines) {
        conceptLines.clear();
        if (lines != null) {
            conceptLines.addAll(lines);
        }
        touch();
    }

    public StageRecord stage(ProductionStage stage) {
        return stages.get(stage);
    }

    public void markStage(ProductionStage stage, StageStatus status, String note) {
        stages.put(stage, new StageRecord(status, note == null ? "" : note, System.currentTimeMillis()));
        touch();
    }

    /**
     * Turns an interrupted or failed stage back into work that can continue.
     * Completed assets stay completed.
     */
    public void reopenUnfinished() {
        for (ProductionStage stage : ProductionStage.values()) {
            StageRecord record = stages.get(stage);
            if (record.status == StageStatus.RUNNING || record.status == StageStatus.FAILED) {
                stages.put(stage, new StageRecord(StageStatus.PENDING, record.note, System.currentTimeMillis()));
            }
        }
        touch();
    }

    public void addDecision(String topic, String choice, String reason, String fallback) {
        decisions.add(new DecisionRecord(topic, choice, reason, fallback == null ? "" : fallback));
        touch();
    }

    public void setReview(String verdict, String summary) {
        this.reviewVerdict = verdict == null ? "" : verdict;
        this.reviewSummary = summary == null ? "" : summary;
        touch();
    }

    public AssetRecord findAsset(String sceneId, String kind) {
        if (sceneId == null || kind == null) {
            return null;
        }
        for (int i = assets.size() - 1; i >= 0; i--) {
            AssetRecord asset = assets.get(i);
            if (sceneId.equals(asset.sceneId) && kind.equals(asset.kind)) {
                return asset;
            }
        }
        return null;
    }

    public void upsertAsset(AssetRecord asset) {
        if (asset == null) {
            return;
        }
        for (int i = 0; i < assets.size(); i++) {
            AssetRecord current = assets.get(i);
            if (asset.sceneId.equals(current.sceneId) && asset.kind.equals(current.kind)) {
                assets.set(i, asset);
                touch();
                return;
            }
        }
        assets.add(asset);
        touch();
    }

    public ProductionStage nextStage() {
        Map<ProductionStage, StageStatus> statuses = new EnumMap<>(ProductionStage.class);
        for (ProductionStage stage : ProductionStage.values()) {
            statuses.put(stage, stages.get(stage).status);
        }
        return ProductionStage.firstOpen(statuses);
    }

    public JSONObject toJson() {
        JSONObject root = new JSONObject();
        root.put("schemaVersion", SCHEMA_VERSION);
        root.put("runId", runId);
        root.put("idea", idea);
        root.put("preset", preset.name());
        root.put("width", width);
        root.put("height", height);
        root.put("createdAt", createdAt);
        root.put("updatedAt", updatedAt);
        root.put("composeAttempts", composeAttempts);
        root.put("reviewVerdict", reviewVerdict);
        root.put("reviewSummary", reviewSummary);
        root.put("referencePath", referencePath);

        JSONObject stageJson = new JSONObject();
        for (ProductionStage stage : ProductionStage.values()) {
            StageRecord record = stages.get(stage);
            JSONObject one = new JSONObject();
            one.put("status", record.status.name());
            one.put("note", record.note);
            one.put("updatedAt", record.updatedAt);
            stageJson.put(stage.name(), one);
        }
        root.put("stages", stageJson);

        JSONArray assetJson = new JSONArray();
        for (AssetRecord asset : assets) {
            JSONObject one = new JSONObject();
            one.put("sceneId", asset.sceneId);
            one.put("kind", asset.kind);
            one.put("path", asset.path);
            one.put("bytes", asset.bytes);
            one.put("status", asset.status.name());
            assetJson.put(one);
        }
        root.put("assets", assetJson);

        JSONArray decisionJson = new JSONArray();
        for (DecisionRecord decision : decisions) {
            JSONObject one = new JSONObject();
            one.put("topic", decision.topic);
            one.put("choice", decision.choice);
            one.put("reason", decision.reason);
            one.put("fallback", decision.fallback);
            decisionJson.put(one);
        }
        root.put("decisions", decisionJson);
        root.put("conceptLines", new JSONArray(conceptLines));
        return root;
    }

    public static ProductionManifest fromJson(JSONObject root) {
        ProductionPipelinePreset preset = ProductionPipelinePreset.CINEMATIC;
        try {
            preset = ProductionPipelinePreset.valueOf(root.optString("preset", "CINEMATIC"));
        } catch (IllegalArgumentException ignored) {
            preset = ProductionPipelinePreset.CINEMATIC;
        }
        ProductionManifest manifest = new ProductionManifest(
                root.optString("runId", "va-unknown"),
                root.optString("idea", ""),
                preset,
                root.optInt("width", 0),
                root.optInt("height", 0),
                root.optLong("createdAt", System.currentTimeMillis()));
        manifest.updatedAt = root.optLong("updatedAt", manifest.createdAt);
        manifest.composeAttempts = root.optInt("composeAttempts", 0);
        manifest.reviewVerdict = root.optString("reviewVerdict", "");
        manifest.reviewSummary = root.optString("reviewSummary", "");
        manifest.referencePath = root.optString("referencePath", "");

        JSONObject stageJson = root.optJSONObject("stages");
        if (stageJson != null) {
            for (ProductionStage stage : ProductionStage.values()) {
                JSONObject one = stageJson.optJSONObject(stage.name());
                if (one == null) {
                    continue;
                }
                StageStatus status = StageStatus.PENDING;
                try {
                    status = StageStatus.valueOf(one.optString("status", "PENDING"));
                } catch (IllegalArgumentException ignored) {
                    status = StageStatus.PENDING;
                }
                manifest.stages.put(stage, new StageRecord(status, one.optString("note", ""), one.optLong("updatedAt", manifest.createdAt)));
            }
        }

        JSONArray assetJson = root.optJSONArray("assets");
        if (assetJson != null) {
            for (int i = 0; i < assetJson.length(); i++) {
                JSONObject one = assetJson.optJSONObject(i);
                if (one == null) {
                    continue;
                }
                StageStatus status = StageStatus.PENDING;
                try {
                    status = StageStatus.valueOf(one.optString("status", "PENDING"));
                } catch (IllegalArgumentException ignored) {
                    status = StageStatus.PENDING;
                }
                manifest.assets.add(new AssetRecord(
                        one.optString("sceneId", ""),
                        one.optString("kind", "CLIP"),
                        one.optString("path", ""),
                        one.optLong("bytes", 0),
                        status));
            }
        }

        JSONArray decisionJson = root.optJSONArray("decisions");
        if (decisionJson != null) {
            for (int i = 0; i < decisionJson.length(); i++) {
                JSONObject one = decisionJson.optJSONObject(i);
                if (one == null) {
                    continue;
                }
                manifest.decisions.add(new DecisionRecord(
                        one.optString("topic", ""),
                        one.optString("choice", ""),
                        one.optString("reason", ""),
                        one.optString("fallback", "")));
            }
        }
        JSONArray lines = root.optJSONArray("conceptLines");
        if (lines != null) {
            for (int i = 0; i < lines.length(); i++) {
                manifest.conceptLines.add(lines.optString(i, ""));
            }
        }
        return manifest;
    }

    private void touch() {
        updatedAt = System.currentTimeMillis();
    }

    public record StageRecord(StageStatus status, String note, long updatedAt) {
    }

    public record AssetRecord(String sceneId, String kind, String path, long bytes, StageStatus status) {
    }

    public record DecisionRecord(String topic, String choice, String reason, String fallback) {
    }
}
