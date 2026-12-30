package de.tki.comfyuicompanion.service.companion;

import de.tki.comfyuicompanion.service.impl.bridge.ProxyUrlValidator;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.function.Function;
import de.tki.comfyuicompanion.client.CompanionHttpClients;

/**
 * GET against a loopback ComfyUI only. Any other host returns -1 and never opens a socket.
 */
public final class LoopbackHttpProbe {

    private final Function<URI, Integer> http;
    private final ProxyUrlValidator validator = new ProxyUrlValidator();

    public LoopbackHttpProbe() {
        this(LoopbackHttpProbe::fetch);
    }

    public LoopbackHttpProbe(Function<URI, Integer> http) {
        this.http = http == null ? uri -> -1 : http;
    }

    public int status(URI uri) {
        if (uri == null || !validator.isValidProxyUrl(uri.toString())) {
            return -1;
        }
        try {
            Integer code = http.apply(uri);
            return code == null ? -1 : code;
        } catch (RuntimeException ex) {
            return -1;
        }
    }

    private static int fetch(URI uri) {
        HttpClient client = CompanionHttpClients.builder()
                .connectTimeout(Duration.ofMillis(800))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofMillis(800))
                .GET()
                .build();
        try {
            return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return -1;
        }
    }
}
