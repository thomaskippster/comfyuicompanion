package de.tki.comfyuicompanion.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.tki.comfyuicompanion.service.impl.RestBridgeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class RestBridgeControllerTest {

    private RestBridgeService restBridgeService;
    private RestBridgeController controller;

    @BeforeEach
    void setUp() {
        restBridgeService = new RestBridgeService();
        restBridgeService.setApiToken("secret123");

        controller = new RestBridgeController(
                restBridgeService,
                null,
                new ObjectMapper(),
                WebClient.builder()
        );
    }

    @Test
    @DisplayName("importWorkflow: should accept workflow when token is valid and consumer is present")
    void shouldAcceptWorkflowWithValidToken() {
        AtomicReference<String> received = new AtomicReference<>();
        restBridgeService.setWorkflowConsumer(received::set);

        var request = de.tki.comfyuicompanion.dto.acl.WorkflowImportAclRequest.fromString("{\"workflow\": 1}");
        ResponseEntity<de.tki.comfyuicompanion.dto.acl.BridgeActionAclResponse> response =
                controller.importWorkflow(request, "Bearer secret123");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo("success");
        assertThat(response.getBody().message()).isEqualTo("Workflow received");
        assertThat(received.get()).contains("1");
    }

    @Test
    @DisplayName("importWorkflow: should reject when auth header is wrong")
    void shouldRejectInvalidToken() {
        var request = de.tki.comfyuicompanion.dto.acl.WorkflowImportAclRequest.fromString("{}");
        ResponseEntity<de.tki.comfyuicompanion.dto.acl.BridgeActionAclResponse> response =
                controller.importWorkflow(request, "Bearer wrongToken");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo("error");
        assertThat(response.getBody().message()).isEqualTo("Unauthorized");
    }

    @Test
    @DisplayName("importWorkflow: should return 503 when consumer is not ready")
    void shouldReturnServiceUnavailableWhenConsumerNotReady() {
        var request = de.tki.comfyuicompanion.dto.acl.WorkflowImportAclRequest.fromString("{\"workflow\": 1}");
        ResponseEntity<de.tki.comfyuicompanion.dto.acl.BridgeActionAclResponse> response =
                controller.importWorkflow(request, "Bearer secret123");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo("error");
        assertThat(response.getBody().message()).isEqualTo("App not ready");
    }

    @Test
    @DisplayName("workflowReady: should deliver API JSON to one-shot consumer")
    void shouldDeliverWorkflowReady() {
        AtomicReference<String> delivered = new AtomicReference<>();
        restBridgeService.setWorkflowReadyConsumer(delivered::set);

        var request = de.tki.comfyuicompanion.dto.acl.WorkflowReadyAclRequest.fromString("{\"prompt\": {\"3\": {}}}");
        ResponseEntity<de.tki.comfyuicompanion.dto.acl.BridgeActionAclResponse> response =
                controller.workflowReady(request, "Bearer secret123");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo("accepted");
        assertThat(delivered.get()).contains("prompt");
    }

    @Test
    @DisplayName("workflowReady: should reject when auth header is missing")
    void shouldRejectWorkflowReadyWithoutToken() {
        var request = de.tki.comfyuicompanion.dto.acl.WorkflowReadyAclRequest.fromString("{\"prompt\": {\"3\": {}}}");
        ResponseEntity<de.tki.comfyuicompanion.dto.acl.BridgeActionAclResponse> response =
                controller.workflowReady(request, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo("error");
        assertThat(response.getBody().message()).isEqualTo("Unauthorized");
    }

    @Test
    @DisplayName("workflowReady: should return 409 conflict when no consumer pending")
    void shouldReturnConflictWhenNoConsumerPending() {
        var request = de.tki.comfyuicompanion.dto.acl.WorkflowReadyAclRequest.fromString("{\"prompt\": {\"3\": {}}}");
        ResponseEntity<de.tki.comfyuicompanion.dto.acl.BridgeActionAclResponse> response =
                controller.workflowReady(request, "Bearer secret123");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo("error");
        assertThat(response.getBody().message()).isEqualTo("No pending conversion request");
    }

    @Test
    @DisplayName("importWorkflow: should reject when API token is not armed")
    void shouldRejectWhenApiTokenNotArmed() {
        restBridgeService.setApiToken(null);
        var request = de.tki.comfyuicompanion.dto.acl.WorkflowImportAclRequest.fromString("{}");
        ResponseEntity<de.tki.comfyuicompanion.dto.acl.BridgeActionAclResponse> response =
                controller.importWorkflow(request, "Bearer anything");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("proxyPreview: should reject when auth header is missing")
    void shouldRejectPreviewWithoutToken() {
        var response = controller.proxyPreview("http://127.0.0.1:8188/preview.png", null).block();

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("proxyPreview: should reject non-loopback URLs (SSRF protection)")
    void shouldRejectExternalUrlsForPreview() {
        var response = controller.proxyPreview("http://google.com/image.png", "Bearer secret123").block();

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("getTemplates: should reject when auth header is missing")
    void shouldRejectTemplatesWithoutToken() {
        var response = controller.getTemplates("http://127.0.0.1:8188", null).block();

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("error").asText()).isEqualTo("Unauthorized");
    }

    @Test
    @DisplayName("getTemplates: should reject when API token is not armed")
    void shouldRejectTemplatesWhenTokenNotArmed() {
        restBridgeService.setApiToken("");
        var response = controller.getTemplates("http://127.0.0.1:8188", "Bearer secret123").block();

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("getTemplates: should reject non-loopback baseUrl (SSRF protection)")
    void shouldRejectExternalBaseUrlForTemplates() {
        var response = controller.getTemplates("http://169.254.169.254", "Bearer secret123").block();

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("error").asText()).contains("loopback");
    }

    @Test
    @DisplayName("getTemplates: should handle connection error gracefully with BAD_GATEWAY")
    void shouldHandleTemplatesConnectionError() {
        var response = controller.getTemplates("http://127.0.0.1:9999", "Bearer secret123").block();

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().has("error")).isTrue();
    }
}
