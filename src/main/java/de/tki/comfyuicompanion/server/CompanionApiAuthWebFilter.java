package de.tki.comfyuicompanion.server;

import de.tki.comfyuicompanion.service.impl.RestBridgeService;
import de.tki.comfyuicompanion.service.impl.bridge.BridgeBearerAuth;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/**
 * Fail-closed bearer check for every companion HTTP route, including
 * {@code /api/v1/*}, {@code /api/templates}, {@code /api/preview}, {@code /import}
 * and {@code /api/workflow-ready}. The server still binds to loopback by default.
 * This filter is defense in depth for anything that can reach that port.
 *
 * <p>CORS preflight ({@code OPTIONS}) is allowed through so the ComfyUI bridge page
 * can send the bearer token on the actual request. {@code GET /api/v1/health} uses
 * the same check; container probes treat HTTP 401 as "process is up".
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CompanionApiAuthWebFilter implements WebFilter {

    private static final Logger logger = LoggerFactory.getLogger(CompanionApiAuthWebFilter.class);
    private static final byte[] UNAUTHORIZED_BODY =
            "{\"status\":\"error\",\"message\":\"Unauthorized\"}".getBytes(StandardCharsets.UTF_8);

    private final RestBridgeService restBridgeService;

    /**
     * Creates the filter.
     *
     * @param restBridgeService source of the live API token
     */
    public CompanionApiAuthWebFilter(RestBridgeService restBridgeService) {
        this.restBridgeService = restBridgeService;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (HttpMethod.OPTIONS.equals(exchange.getRequest().getMethod())) {
            return chain.filter(exchange);
        }
        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (BridgeBearerAuth.isAuthorized(restBridgeService.getExpectedApiToken(), authHeader)) {
            return chain.filter(exchange);
        }
        String path = exchange.getRequest().getPath().pathWithinApplication().value();
        logger.warn("REST API unauthorized request for {}", path);
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return exchange.getResponse().writeWith(Mono.just(
                exchange.getResponse().bufferFactory().wrap(UNAUTHORIZED_BODY)));
    }
}
