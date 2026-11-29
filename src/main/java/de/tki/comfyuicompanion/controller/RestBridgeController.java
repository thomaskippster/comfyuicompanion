package de.tki.comfyuicompanion.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.tki.comfyuicompanion.service.impl.ConfigService;
import de.tki.comfyuicompanion.service.impl.RestBridgeService;
import de.tki.comfyuicompanion.service.impl.bridge.BridgeBearerAuth;
import de.tki.comfyuicompanion.util.ConfigConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.net.InetAddress;
import java.net.URI;

/**
 * Enterprise Reactive Controller consolidating ComfyUI Canvas Bridge communication:
 * 1. /import -> Direct 1-click workflow import from the floating Rocket button
 * 2. /api/workflow-ready -> Browser graphToPrompt conversion callback
 * 3. /api/templates -> Proxied template catalog from ComfyUI
 * 4. /api/preview -> SSRF-hardened thumbnail preview proxy
 */
@RestController
@CrossOrigin(originPatterns = {"http://localhost:*", "http://127.0.0.1:*", "http://[::1]:*"})
public class RestBridgeController {

    private static final Logger logger = LoggerFactory.getLogger(RestBridgeController.class);

    private final RestBridgeService restBridgeService;
    private final ConfigService configService;
    private final ObjectMapper objectMapper;
    private final WebClient webClient;

    /**
     * Constructs a new RestBridgeController.
     *
     * @param restBridgeService The service handling business logic for the REST bridge.
     * @param configService     The configuration service.
     * @param objectMapper      The ObjectMapper for JSON processing.
     * @param webClientBuilder  The WebClient.Builder for creating WebClient instances.
     */
    @Autowired
    public RestBridgeController(RestBridgeService restBridgeService,
                                @Autowired(required = false) ConfigService configService,
                                ObjectMapper objectMapper,
                                WebClient.Builder webClientBuilder) {
        this.restBridgeService = restBridgeService;
        this.configService = configService;
        this.objectMapper = objectMapper;
        this.webClient = webClientBuilder.build();
    }

    /**
     * Imports a workflow JSON payload directly from the floating Rocket button.
     * Uses Anti-Corruption Layer (ACL) request and response records for type safety and insulation.
     *
     * @param request    The validated ACL request containing the workflow payload.
     * @param authHeader The authorization header to validate the request.
     * @return A ResponseEntity containing the BridgeActionAclResponse indicating success or failure.
     */
    @PostMapping(value = "/import", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<de.tki.comfyuicompanion.dto.acl.BridgeActionAclResponse> importWorkflow(
            @RequestBody de.tki.comfyuicompanion.dto.acl.WorkflowImportAclRequest request,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader) {
        if (!isAuthorized(authHeader)) {
            logger.warn("REST Bridge /import: Unauthorized request.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(de.tki.comfyuicompanion.dto.acl.BridgeActionAclResponse.error("Unauthorized"));
        }

        boolean accepted = restBridgeService.consumeWorkflow(request.toDomainWorkflowJson());
        if (accepted) {
            return ResponseEntity.ok(de.tki.comfyuicompanion.dto.acl.BridgeActionAclResponse.success("Workflow received"));
        } else {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(de.tki.comfyuicompanion.dto.acl.BridgeActionAclResponse.error("App not ready"));
        }
    }

    /**
     * Handles the callback for browser graphToPrompt conversion.
     * Uses Anti-Corruption Layer (ACL) request and response records for type safety and domain isolation.
     *
     * @param request The validated ACL request containing the converted graph prompt payload.
     * @return A ResponseEntity containing the BridgeActionAclResponse indicating whether the conversion was accepted.
     */
    @PostMapping(value = "/api/workflow-ready", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<de.tki.comfyuicompanion.dto.acl.BridgeActionAclResponse> workflowReady(
            @RequestBody de.tki.comfyuicompanion.dto.acl.WorkflowReadyAclRequest request,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader) {
        if (!isAuthorized(authHeader)) {
            logger.warn("REST Bridge /api/workflow-ready: Unauthorized request.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(de.tki.comfyuicompanion.dto.acl.BridgeActionAclResponse.error("Unauthorized"));
        }

        boolean accepted = restBridgeService.consumeWorkflowReady(request.toDomainPromptJson());
        if (accepted) {
            return ResponseEntity.ok(de.tki.comfyuicompanion.dto.acl.BridgeActionAclResponse.accepted());
        } else {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(de.tki.comfyuicompanion.dto.acl.BridgeActionAclResponse.error("No pending conversion request"));
        }
    }

    /**
     * Retrieves the templates index from ComfyUI, proxying the request.
     *
     * @param requestedBaseUrl Optional base URL to request templates from.
     * @return A Mono emitting a ResponseEntity containing the templates index JSON.
     */
    @GetMapping(value = "/api/templates", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<ResponseEntity<JsonNode>> getTemplates(
            @RequestParam(value = "baseUrl", required = false) String requestedBaseUrl,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader) {
        if (!isAuthorized(authHeader)) {
            logger.warn("REST Bridge /api/templates: Unauthorized request.");
            ObjectNode errNode = objectMapper.createObjectNode();
            errNode.put("error", "Unauthorized");
            return Mono.just(ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(errNode));
        }
        if (requestedBaseUrl != null && !requestedBaseUrl.isBlank() && !isValidProxyUrl(requestedBaseUrl)) {
            ObjectNode errNode = objectMapper.createObjectNode();
            errNode.put("error", "baseUrl must be an http(s) loopback URL");
            return Mono.just(ResponseEntity.badRequest().body(errNode));
        }

        return restBridgeService.getTemplatesIndex(requestedBaseUrl, webClient, objectMapper)
                .map(ResponseEntity::ok)
                .onErrorResume(ex -> {
                    logger.error("Failed to fetch templates from ComfyUI: {}", ex.getMessage());
                    ObjectNode errNode = objectMapper.createObjectNode();
                    errNode.put("error", "Failed to fetch templates index from ComfyUI: " + ex.getMessage());
                    return Mono.just(ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(errNode));
                });
    }

    /**
     * Proxies thumbnail preview images with SSRF hardening.
     *
     * @param remoteUrl The remote URL of the image preview to fetch.
     * @return A Mono emitting a ResponseEntity containing the byte array of the image.
     */
    @GetMapping("/api/preview")
    public Mono<ResponseEntity<byte[]>> proxyPreview(
            @RequestParam("url") String remoteUrl,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader) {
        if (!isAuthorized(authHeader)) {
            logger.warn("REST Bridge /api/preview: Unauthorized request.");
            return Mono.just(ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
        }
        if (remoteUrl == null || !isValidProxyUrl(remoteUrl)) {
            return Mono.just(ResponseEntity.badRequest().build());
        }

        return webClient.get()
                .uri(remoteUrl)
                .header(HttpHeaders.USER_AGENT, "ComfyCompanion-ReactiveBridge/1.0")
                .exchangeToMono(response -> {
                    if (response.statusCode().is2xxSuccessful()) {
                        MediaType contentType = response.headers().contentType().orElse(MediaType.IMAGE_PNG);
                        return response.bodyToMono(byte[].class)
                                .map(bytes -> ResponseEntity.ok().contentType(contentType).body(bytes));
                    }

                    String fallback = getFallbackUrl(remoteUrl);
                    if (fallback != null && isValidProxyUrl(fallback)) {
                        return webClient.get()
                                .uri(fallback)
                                .header(HttpHeaders.USER_AGENT, "ComfyCompanion-ReactiveBridge/1.0")
                                .exchangeToMono(fbResponse -> {
                                    if (fbResponse.statusCode().is2xxSuccessful()) {
                                        MediaType fbType = fbResponse.headers().contentType().orElse(MediaType.IMAGE_PNG);
                                        return fbResponse.bodyToMono(byte[].class)
                                                .map(bytes -> ResponseEntity.ok().contentType(fbType).body(bytes));
                                    }
                                    return Mono.just(ResponseEntity.status(fbResponse.statusCode()).<byte[]>build());
                                });
                    }
                    return Mono.just(ResponseEntity.status(response.statusCode()).<byte[]>build());
                })
                .onErrorResume(ex -> {
                    logger.warn("Preview fetch error for {}: {}", remoteUrl, ex.getMessage());
                    return Mono.just(ResponseEntity.status(HttpStatus.BAD_GATEWAY).<byte[]>build());
                });
    }

    private boolean isAuthorized(String authHeader) {
        return BridgeBearerAuth.isAuthorized(restBridgeService.getExpectedApiToken(), authHeader);
    }

    private boolean isValidProxyUrl(String urlStr) {
        if (urlStr == null || urlStr.isBlank()) {
            return false;
        }
        try {
            URI uri = new URI(urlStr);
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
                return false;
            }
            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                return false;
            }
            if (!isLoopbackLiteral(host)) {
                return false;
            }
            return InetAddress.getByName(host).isLoopbackAddress();
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isLoopbackLiteral(String host) {
        if (host == null) return false;
        if (host.equals("::1") || host.equals("0:0:0:0:0:0:0:1") || host.equalsIgnoreCase("localhost")) {
            return true;
        }
        return host.startsWith("127.");
    }

    private String getFallbackUrl(String url) {
        int lastDot = url.lastIndexOf('.');
        if (lastDot != -1) {
            String base = url.substring(0, lastDot);
            String ext = url.substring(lastDot);
            if (base.endsWith("-1")) {
                return base.substring(0, base.length() - 2) + ext;
            }
        }
        return null;
    }
}
