package de.tki.comfyuicompanion.client;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * Central factory for {@link HttpClient} instances used across the Companion.
 *
 * <p>Provides cached, shared client profiles for the most common use cases and a
 * {@link #builder()} for special configurations. Sharing clients avoids spawning
 * a selector thread and executor per call site — the JDK {@code HttpClient} is
 * thread-safe and designed to be reused.</p>
 *
 * <h2>Profiles</h2>
 * <ul>
 *   <li>{@link #standard()} — 10s connect, follows all redirects. Default for API calls
 *       (Civitai, HuggingFace, ComfyUI gateway).</li>
 *   <li>{@link #normalRedirects()} — 10s connect, NORMAL redirects. Images, workflow files,
 *       node databases.</li>
 *   <li>{@link #probe()} — 2s connect, never redirects. Health checks, diagnostics,
 *       lifecycle probes.</li>
 *   <li>{@link #download()} — 5s connect, ALWAYS redirects, HTTP/1.1. Large file downloads
 *       and segmented transfers.</li>
 * </ul>
 *
 * <p>For anything else, use {@link #builder()} which pre-applies the standard defaults
 * (10s connect, ALWAYS redirects) and can be overridden:</p>
 * <pre>{@code
 * HttpClient client = CompanionHttpClients.builder()
 *         .connectTimeout(Duration.ofSeconds(15))
 *         .executor(myExecutor)
 *         .build();
 * }</pre>
 */
public final class CompanionHttpClients {

    private static final HttpClient STANDARD = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.ALWAYS)
            .build();

    private static final HttpClient NORMAL_REDIRECTS = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static final HttpClient PROBE = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private static final HttpClient DOWNLOAD = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.ALWAYS)
            .version(HttpClient.Version.HTTP_1_1)
            .build();

    private CompanionHttpClients() {
        // Utility class — no instances.
    }

    /**
     * Standard client: 10s connect timeout, follows all redirects.
     * Suitable for most API calls (Civitai, HuggingFace, ComfyUI).
     */
    public static HttpClient standard() {
        return STANDARD;
    }

    /**
     * Client with NORMAL redirect policy: 10s connect timeout.
     * Suitable for images, workflow files, and node databases where
     * redirect loops should not be followed blindly.
     */
    public static HttpClient normalRedirects() {
        return NORMAL_REDIRECTS;
    }

    /**
     * Fast probe client: 2s connect timeout, never follows redirects.
     * Suitable for health checks, diagnostics, and lifecycle probes
     * where a quick answer matters more than completeness.
     */
    public static HttpClient probe() {
        return PROBE;
    }

    /**
     * Download client: 5s connect timeout, ALWAYS redirects, HTTP/1.1.
     * Suitable for large file downloads and segmented transfers where
     * HTTP/2 multiplexing can interfere with range requests.
     */
    public static HttpClient download() {
        return DOWNLOAD;
    }

    /**
     * Returns a fresh builder pre-configured with standard defaults
     * (10s connect timeout, ALWAYS redirects). Override as needed for
     * custom timeouts, executors, or HTTP versions.
     *
     * <p>Each call returns a new builder — the resulting {@link HttpClient}
     * is not shared. Use the named profiles above when a shared instance
     * suffices.</p>
     */
    public static HttpClient.Builder builder() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.ALWAYS);
    }
}