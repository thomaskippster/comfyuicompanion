package de.tki.comfyuicompanion.service.pipeline.production;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Process runner used by ffprobe, loudness, and frame sampling.
 */
public final class ProcessExternalCommand implements ExternalCommand {

    static final int MAX_BYTES = 2_000_000;

    @Override
    public CommandResult execute(List<String> command, long timeoutMillis) throws Exception {
        if (command == null || command.isEmpty()) {
            throw new IllegalArgumentException("command is required");
        }
        Process process = new ProcessBuilder(command).start();
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        Thread outThread = Thread.ofVirtual().start(() -> drain(process.getInputStream(), stdout));
        Thread errThread = Thread.ofVirtual().start(() -> drain(process.getErrorStream(), stderr));
        boolean finished;
        try {
            finished = process.waitFor(Math.max(1, timeoutMillis), TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw ex;
        }
        if (!finished) {
            process.destroyForcibly();
            joinQuiet(outThread);
            joinQuiet(errThread);
            return new CommandResult(-1, stdout.toByteArray(), stderr.toByteArray(), true);
        }
        joinQuiet(outThread);
        joinQuiet(errThread);
        return new CommandResult(process.exitValue(), stdout.toByteArray(), stderr.toByteArray(), false);
    }

    private static void drain(InputStream input, ByteArrayOutputStream output) {
        byte[] buffer = new byte[8192];
        try (input) {
            int read;
            while ((read = input.read(buffer)) >= 0) {
                int room = MAX_BYTES - output.size();
                if (room <= 0) {
                    continue;
                }
                output.write(buffer, 0, Math.min(read, room));
            }
        } catch (IOException ignored) {
            // The caller reports a missing tool or a short capture.
        }
    }

    private static void joinQuiet(Thread thread) {
        try {
            thread.join(1000);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
