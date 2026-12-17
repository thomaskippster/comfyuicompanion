package de.tki.comfyuicompanion.ui.dialog;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FirstRunSetupDialogTest {

    @Test
    void modelCountStopsAtTheRequestedLimit(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("checkpoints"));
        Files.writeString(root.resolve("checkpoints/one.safetensors"), "a");
        Files.writeString(root.resolve("checkpoints/two.ckpt"), "b");
        Files.writeString(root.resolve("notes.txt"), "ignore");
        Path nested = root.resolve("loras/extra");
        Files.createDirectories(nested);
        Files.writeString(nested.resolve("three.gguf"), "c");

        assertEquals(1, FirstRunSetupDialog.countModelFiles(root, 1));
        assertEquals(3, FirstRunSetupDialog.countModelFiles(root));
        assertEquals(0, FirstRunSetupDialog.countModelFiles(root.resolve("missing"), 1));
    }
}
