package de.tki.comfyuicompanion.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class PathResolverTest {

    private PathResolver pathResolver;
    
    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        pathResolver = new PathResolver();
    }

    @Test
    void testResolveAbsolute() {
        Path absolutePath = tempDir.resolve("absolute").toAbsolutePath();
        assertEquals(absolutePath, pathResolver.resolve(absolutePath.toString()));
    }

    @Test
    void testResolveRelativeWithRoot() {
        pathResolver.setComfyUIRoot(tempDir.toString());
        Path resolved = pathResolver.resolve("models/checkpoints");
        assertEquals(tempDir.resolve("models/checkpoints"), resolved);
    }

    @Test
    void testResolveCaseInsensitive() throws IOException {
        Path models = Files.createDirectory(tempDir.resolve("Models"));
        Path checkpoints = Files.createDirectory(models.resolve("Checkpoints"));
        
        Path resolved = pathResolver.resolveCaseInsensitive(tempDir, "models");
        assertEquals(models, resolved);
        
        Path resolvedCheckpoints = pathResolver.resolveCaseInsensitive(models, "checkpoints");
        assertEquals(checkpoints, resolvedCheckpoints);
    }

    @Test
    void testFindCustomNodes() throws IOException {
        Path root = Files.createDirectory(tempDir.resolve("ComfyUI_Root"));
        Path customNodes = Files.createDirectories(root.resolve("custom_nodes"));
        
        assertEquals(customNodes, pathResolver.findCustomNodes(root));
        
        // Portable layout
        Path portableRoot = Files.createDirectory(tempDir.resolve("Portable"));
        Path portableCustomNodes = Files.createDirectories(portableRoot.resolve("resources/ComfyUI/custom_nodes"));
        
        assertEquals(portableCustomNodes, pathResolver.findCustomNodes(portableRoot));
    }
    
    @Test
    void testResolvePathWithMultipleSegments() throws IOException {
        Files.createDirectories(tempDir.resolve("models/checkpoints"));
        pathResolver.setComfyUIRoot(tempDir.toString());
        
        // This should find 'models/checkpoints' even if input is 'MODELS/CHECKPOINTS'
        // if we implement recursive case-insensitive resolution.
        Path resolved = pathResolver.resolveCaseInsensitiveRecursive(tempDir, "MODELS/CHECKPOINTS");
        assertEquals(tempDir.resolve("models/checkpoints"), resolved);
    }

    @Test
    void extraPathsStayStableWhileAnotherThreadRegistersThem(@TempDir Path extraDir) throws Exception {
        Path archive = Files.createDirectory(extraDir.resolve("checkpoints"));
        AtomicBoolean failed = new AtomicBoolean(false);
        Thread writer = new Thread(() -> {
            for (int i = 0; i < 400; i++) {
                if (i % 40 == 0) {
                    pathResolver.clearExtraModelPaths();
                }
                pathResolver.addExtraModelPath("checkpoints", archive);
                pathResolver.addExtraModelPath("unet", archive);
            }
        });
        writer.start();
        for (int i = 0; i < 400; i++) {
            try {
                Map<String, List<Path>> snapshot = pathResolver.getAllExtraModelPaths();
                for (List<Path> paths : snapshot.values()) {
                    for (Path path : new ArrayList<>(paths)) {
                        assertNotNull(path);
                    }
                }
                assertNotNull(pathResolver.getModelPaths("checkpoints"));
            } catch (RuntimeException ex) {
                failed.set(true);
                break;
            }
        }
        writer.join();
        assertFalse(failed.get(), "Reading extra model paths must not throw while they are rebuilt");
    }
}
