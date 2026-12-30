package de.tki.comfyuicompanion.server;

import de.tki.comfyuicompanion.service.impl.RestBridgeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class CompanionApiAuthWebFilterTest {

    private RestBridgeService restBridgeService;
    private CompanionApiAuthWebFilter filter;

    @BeforeEach
    void setUp() {
        restBridgeService = new RestBridgeService();
        restBridgeService.setApiToken("secret123");
        filter = new CompanionApiAuthWebFilter(restBridgeService);
    }

    @Test
    @DisplayName("health rejects a missing token, including when the token is not armed")
    void healthRequiresBearer() {
        restBridgeService.setApiToken(null);
        assertRejected(MockServerHttpRequest.get("/api/v1/health").build());
    }

    @Test
    @DisplayName("health accepts the armed bearer token")
    void healthAcceptsArmedToken() {
        assertContinued(MockServerHttpRequest.get("/api/v1/health")
                .header(HttpHeaders.AUTHORIZATION, "Bearer secret123")
                .build());
    }

    @Test
    @DisplayName("generate, import, workflow-ready and preview reject a missing token")
    void everyRouteRejectsMissingToken() {
        assertRejected(MockServerHttpRequest.post("/api/v1/generate").build());
        assertRejected(MockServerHttpRequest.post("/import").build());
        assertRejected(MockServerHttpRequest.post("/api/workflow-ready").build());
        assertRejected(MockServerHttpRequest.get("/api/preview").queryParam("url", "http://127.0.0.1/a.png").build());
        assertRejected(MockServerHttpRequest.get("/api/templates").build());
    }

    @Test
    @DisplayName("a blank token fails closed even when a bearer header is present")
    void blankTokenFailsClosed() {
        restBridgeService.setApiToken("  ");
        assertRejected(MockServerHttpRequest.get("/api/v1/image/out.png")
                .header(HttpHeaders.AUTHORIZATION, "Bearer secret123")
                .build());
    }

    @Test
    @DisplayName("templates accept the armed bearer token")
    void templatesAcceptArmedToken() {
        assertContinued(MockServerHttpRequest.get("/api/templates")
                .queryParam("baseUrl", "http://127.0.0.1:8188")
                .header(HttpHeaders.AUTHORIZATION, "Bearer secret123")
                .build());
    }

    @Test
    @DisplayName("templates reject a wrong token")
    void templatesRejectWrongToken() {
        assertRejected(MockServerHttpRequest.get("/api/templates")
                .header(HttpHeaders.AUTHORIZATION, "Bearer other")
                .build());
    }

    @Test
    @DisplayName("CORS preflight is not rejected")
    void optionsPreflightPasses() {
        assertContinued(MockServerHttpRequest.options("/import").build());
    }

    private void assertRejected(MockServerHttpRequest request) {
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicBoolean continued = new AtomicBoolean();
        filter.filter(exchange, continueChain(continued)).block();
        assertThat(continued).isFalse();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private void assertContinued(MockServerHttpRequest request) {
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicBoolean continued = new AtomicBoolean();
        filter.filter(exchange, continueChain(continued)).block();
        assertThat(continued).isTrue();
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    private static WebFilterChain continueChain(AtomicBoolean continued) {
        return exchange -> {
            continued.set(true);
            return Mono.empty();
        };
    }
}
