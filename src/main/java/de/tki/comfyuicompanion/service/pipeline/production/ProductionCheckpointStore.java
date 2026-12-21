package de.tki.comfyuicompanion.service.pipeline.production;

import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/**
 * Writes one JSON manifest per run so an interrupted render can continue
 * from the last completed stage and asset.
 */
public final class ProductionCheckpointStore {

    private final Path runsRoot;

    public ProductionCheckpointStore(Path runsRoot) {
        if (runsRoot == null) {
            throw new IllegalArgumentException("runsRoot is required");
        }
        this.runsRoot = runsRoot;
    }

    public Path runsRoot() {
        return runsRoot;
    }

    public Path runDirectory(String runId) {
        return runsRoot.resolve(safe(runId));
    }

    public Path manifestFile(String runId) {
        return runDirectory(runId).resolve("manifest.json");
    }

    public Optional<ProductionManifest> load(String runId) {
        Path file = manifestFile(runId);
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            return Optional.of(ProductionManifest.fromJson(new JSONObject(text)));
        } catch (RuntimeException | IOException ex) {
            return Optional.empty();
        }
    }

    public void save(ProductionManifest manifest) throws IOException {
        if (manifest == null) {
            throw new IllegalArgumentException("manifest is required");
        }
        Path directory = runDirectory(manifest.runId());
        Files.createDirectories(directory);
        Path target = directory.resolve("manifest.json");
        Path temp = directory.resolve("manifest.json.tmp");
        Files.writeString(temp, manifest.toJson().toString(2), StandardCharsets.UTF_8);
        move(temp, target);
    }

    /**
     * Copies the current manifest aside so a fresh run keeps the previous document.
     */
    public void archive(String runId) throws IOException {
        Path target = manifestFile(runId);
        if (!Files.isRegularFile(target)) {
            return;
        }
        Path archived = target.resolveSibling("manifest-archived-" + System.currentTimeMillis() + ".json");
        Files.copy(target, archived, StandardCopyOption.REPLACE_EXISTING);
    }

    public void writeSibling(String runId, String name, String content) throws IOException {
        Path directory = runDirectory(runId);
        Files.createDirectories(directory);
        Files.writeString(directory.resolve(safeFile(name)), content == null ? "" : content, StandardCharsets.UTF_8);
    }

    private static void move(Path temp, Path target) throws IOException {
        try {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String safe(String runId) {
        String raw = runId == null || runId.isBlank() ? "va-unknown" : runId.trim();
        return raw.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private static String safeFile(String name) {
        String raw = name == null || name.isBlank() ? "note.txt" : name.trim();
        return raw.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
