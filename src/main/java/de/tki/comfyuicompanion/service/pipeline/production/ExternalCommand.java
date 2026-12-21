package de.tki.comfyuicompanion.service.pipeline.production;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Runs one local process. Tests substitute a fake so probes stay deterministic.
 */
@FunctionalInterface
public interface ExternalCommand {

    CommandResult execute(List<String> command, long timeoutMillis) throws Exception;

    /**
     * @param exitCode process exit code, or -1 when the process did not finish
     * @param stdout captured standard output, capped by the runner
     * @param stderr captured standard error, capped by the runner
     * @param timedOut true when the timeout elapsed
     */
    record CommandResult(int exitCode, byte[] stdout, byte[] stderr, boolean timedOut) {
        public CommandResult {
            stdout = stdout == null ? new byte[0] : stdout;
            stderr = stderr == null ? new byte[0] : stderr;
        }

        public String stdoutText() {
            return new String(stdout, StandardCharsets.UTF_8);
        }

        public String stderrText() {
            return new String(stderr, StandardCharsets.UTF_8);
        }

        public String combinedText() {
            return stdoutText() + "\n" + stderrText();
        }
    }
}
