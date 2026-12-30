package de.tki.comfyuicompanion.service.impl;

import de.tki.comfyuicompanion.service.impl.ConfigService;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import de.tki.comfyuicompanion.client.CompanionHttpClients;

/**
 * Service providing HTTP API interaction with the ComfyUI backend server,
 * encapsulating endpoint calls, payload submissions, and polling functions.
 */
@Service
/**
 * Represents the comfy api client class.
 */
public class ComfyApiClient {

    private static final Logger logger = LoggerFactory.getLogger(ComfyApiClient.class);

    private final ConfigService configService;
    private final HttpClient httpClient;
    private final de.tki.comfyuicompanion.service.gateway.ComfyUiGateway comfyUiGateway;
    private final de.tki.comfyuicompanion.service.prompt.sanitization.PromptSanitizationPipeline promptSanitizer;

    @Autowired
    public ComfyApiClient(ConfigService configService,
                          @Autowired(required = false) de.tki.comfyuicompanion.service.gateway.ComfyUiGateway comfyUiGateway,
                          @Autowired(required = false) de.tki.comfyuicompanion.service.prompt.sanitization.PromptSanitizationPipeline promptSanitizer) {
        this.configService = configService;
        this.comfyUiGateway = comfyUiGateway;
        this.promptSanitizer = promptSanitizer != null ? promptSanitizer : de.tki.comfyuicompanion.service.prompt.sanitization.PromptSanitizationPipeline.createDefault();
        this.httpClient = CompanionHttpClients.builder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public ComfyApiClient(ConfigService configService, de.tki.comfyuicompanion.service.gateway.ComfyUiGateway comfyUiGateway) {
        this(configService, comfyUiGateway, null);
    }

    /**
     * Checks if the ComfyUI server is reachable and responding with 200 OK on /object_info.
     */
    public boolean isServerOnline() {
        if (comfyUiGateway != null) {
            return comfyUiGateway.isServerOnline();
        }
        return isServerOnline(configService.getComfyUIUrl());
    }

    /**
     * Handles the is server online operation.
     * @param comfyUrl the comfyUrl
     * @return the boolean result
     */
    public boolean isServerOnline(String comfyUrl) {
        try {
            HttpResponse<String> response = fetchObjectInfoRaw(comfyUrl);
            return response != null && response.statusCode() == 200;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Fetches raw response from /object_info endpoint.
     */
    public HttpResponse<String> fetchObjectInfoRaw(String comfyUrl) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(comfyUrl + "/object_info"))
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /**
     * Fetches and parses /object_info as a JSONObject.
     */
    public JSONObject getObjectInfo() throws IOException, InterruptedException {
        return getObjectInfo(configService.getComfyUIUrl());
    }

    /**
     * Handles the get object info operation.
     * @param comfyUrl the comfyUrl
     * @return the JSONObject result
     * @throws IOException if an error occurs
     * @throws InterruptedException if an error occurs
     */
    public JSONObject getObjectInfo(String comfyUrl) throws IOException, InterruptedException {
        HttpResponse<String> response = fetchObjectInfoRaw(comfyUrl);
        if (response != null && response.statusCode() == 200) {
            return new JSONObject(response.body());
        }
        throw new IOException("Failed to fetch object_info. Status: " + (response != null ? response.statusCode() : "null"));
    }

    /**
     * Sends a GUI workflow for conversion to API format via /cmfc/convert-workflow.
     */
    public HttpResponse<String> convertWorkflow(JSONObject workflowJson, String callbackUrl) throws IOException, InterruptedException {
        return convertWorkflow(configService.getComfyUIUrl(), workflowJson, callbackUrl);
    }

    /**
     * Handles the convert workflow operation.
     * @param comfyUrl the comfyUrl
     * @param workflowJson the workflowJson
     * @param callbackUrl the callbackUrl
     * @return the HttpResponse<String> result
     * @throws IOException if an error occurs
     * @throws InterruptedException if an error occurs
     */
    public HttpResponse<String> convertWorkflow(String comfyUrl, JSONObject workflowJson, String callbackUrl) throws IOException, InterruptedException {
        JSONObject convRequest = new JSONObject();
        convRequest.put("workflow", workflowJson.has("nodes") ? workflowJson : workflowJson.optJSONObject("workflow"));
        convRequest.put("callbackUrl", callbackUrl);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(comfyUrl + "/cmfc/convert-workflow"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(convRequest.toString()))
                .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /**
     * Uploads an input image or audio file to the ComfyUI input directory via /upload/image.
     * @return The filename returned by ComfyUI.
     */
    public String uploadInputImage(File imageFile) throws IOException, InterruptedException {
        if (comfyUiGateway != null) {
            try {
                return comfyUiGateway.uploadAsset(imageFile).join();
            } catch (Exception e) {
                logger.warn("Gateway upload failed, falling back to direct client: {}", e.getMessage());
            }
        }
        return uploadInputImage(configService.getComfyUIUrl(), imageFile);
    }

    /**
     * Handles the upload input image operation.
     * @param comfyUrl the comfyUrl
     * @param imageFile the imageFile
     * @return the String result
     * @throws IOException if an error occurs
     * @throws InterruptedException if an error occurs
     */
    public String uploadInputImage(String comfyUrl, File imageFile) throws IOException, InterruptedException {
        if (imageFile == null || !imageFile.exists()) {
            throw new IllegalArgumentException("File does not exist or is null");
        }
        String boundary = "---" + System.currentTimeMillis() + "---";
        String mimeType = imageFile.getName().endsWith(".wav") ? "audio/wav" : (imageFile.getName().endsWith(".mp3") ? "audio/mpeg" : "image/png");

        byte[] header = ("--" + boundary + "\r\n" +
                "Content-Disposition: form-data; name=\"image\"; filename=\"" + imageFile.getName() + "\"\r\n" +
                "Content-Type: " + mimeType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] footer = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] fileBytes = Files.readAllBytes(imageFile.toPath());

        List<byte[]> body = List.of(header, fileBytes, footer);

        HttpRequest uploadReq = HttpRequest.newBuilder()
                .uri(URI.create(comfyUrl + "/upload/image"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArrays(body))
                .build();

        HttpResponse<String> uploadRes = httpClient.send(uploadReq, HttpResponse.BodyHandlers.ofString());
        if (uploadRes.statusCode() == 200) {
            JSONObject resObj = new JSONObject(uploadRes.body());
            return resObj.getString("name");
        } else {
            throw new IOException("Upload failed. Status: " + uploadRes.statusCode() + " Body: " + uploadRes.body());
        }
    }

    /**
     * Posts prompt JSON payload to /prompt.
     */
    public HttpResponse<String> postPrompt(String jsonPayload) throws IOException, InterruptedException {
        return postPrompt(configService.getComfyUIUrl(), jsonPayload);
    }

    /**
     * Handles the post prompt operation.
     * @param comfyUrl the comfyUrl
     * @param jsonPayload the jsonPayload
     * @return the HttpResponse<String> result
     * @throws IOException if an error occurs
     * @throws InterruptedException if an error occurs
     */
    public HttpResponse<String> postPrompt(String comfyUrl, String jsonPayload) throws IOException, InterruptedException {
        String safePayload = jsonPayload;
        try {
            org.json.JSONObject obj = new org.json.JSONObject(jsonPayload);
            org.json.JSONObject promptObj = obj.has("prompt") ? obj.optJSONObject("prompt") : obj;
            if (promptObj != null) {
                if (promptObj.has("nodes")) {
                    org.json.JSONObject flattened = de.tki.comfyuicompanion.service.impl.ComfyPipelineService.flattenWorkflow(promptObj);
                    org.json.JSONObject apiPayload = de.tki.comfyuicompanion.service.impl.ComfyPipelineService.convertUiToApi(flattened);
                    promptObj = apiPayload.getJSONObject("prompt");
                    obj.put("prompt", promptObj);
                } else if (!obj.has("prompt")) {
                    obj = new org.json.JSONObject().put("prompt", promptObj);
                }
                de.tki.comfyuicompanion.service.PromptBlueprintApiService.cleanNonNodeKeys(promptObj);
                de.tki.comfyuicompanion.service.PromptBlueprintApiService.sanitizeAllSeedsInPrompt(promptObj);
                try {
                    org.json.JSONObject objectInfo = getObjectInfo(comfyUrl);
                    if (objectInfo != null) {
                        if (promptSanitizer != null) {
                            promptSanitizer.sanitize(promptObj, objectInfo);
                        }
                        de.tki.comfyuicompanion.service.PromptBlueprintApiService.sanitizeModelInputs(promptObj, objectInfo);
                    }
                } catch (Exception ignored) {
                    logger.debug("Ignored non-fatal exception: {}", ignored.getMessage());
                }
                safePayload = obj.toString();
            }
        } catch (Exception ignored) {
            logger.debug("Ignored non-fatal exception: {}", ignored.getMessage());
        }

        HttpRequest promptReq = HttpRequest.newBuilder()
                .uri(URI.create(comfyUrl + "/prompt"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(safePayload))
                .build();

        HttpResponse<String> response = httpClient.send(promptReq, HttpResponse.BodyHandlers.ofString());
        if (response != null && response.statusCode() >= 400) {
            diagnoseAndLogNodeErrors(response.body());
        }
        return response;
    }

    /**
     * Sends an execution interrupt request to the running ComfyUI server.
     *
     * @return true if the interrupt request was successfully accepted by ComfyUI, false otherwise
     */
    public boolean interrupt() {
        return interrupt(configService != null ? configService.getComfyUIUrl() : "http://127.0.0.1:8188");
    }

    /**
     * Sends an execution interrupt request to the specified ComfyUI server URL.
     *
     * @param serverUrl the base URL of the ComfyUI server
     * @return true if the interrupt request was successfully accepted by ComfyUI, false otherwise
     */
    public boolean interrupt(String serverUrl) {
        if (serverUrl == null || serverUrl.isBlank()) {
            return false;
        }
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(serverUrl + "/interrupt"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .timeout(Duration.ofSeconds(4))
                    .build();
            HttpResponse<String> resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            logger.info("🛑 [ComfyApiClient] Sent /interrupt to ComfyUI (HTTP {})", resp.statusCode());
            return resp.statusCode() >= 200 && resp.statusCode() < 300;
        } catch (Exception e) {
            logger.warn("Failed to send /interrupt to ComfyUI at {}: {}", serverUrl, e.getMessage());
            return false;
        }
    }

    /**
     * Extracts missing custom node class types from a ComfyUI error response payload.
     *
     * @param responseBody JSON error response from ComfyUI /prompt
     * @return list of missing class types
     */
    public static List<String> extractMissingNodeClassesFromErrorResponse(String responseBody) {
        List<String> missingClasses = new ArrayList<>();
        if (responseBody == null || responseBody.isBlank()) return missingClasses;
        try {
            JSONObject errorJson = new JSONObject(responseBody);
            JSONObject nodeErrors = errorJson.optJSONObject("node_errors");
            if (nodeErrors != null) {
                for (String nodeId : nodeErrors.keySet()) {
                    JSONObject nodeErr = nodeErrors.optJSONObject(nodeId);
                    if (nodeErr != null) {
                        String classType = nodeErr.optString("class_type", "");
                        JSONArray errList = nodeErr.optJSONArray("errors");
                        if (errList != null) {
                            for (int i = 0; i < errList.length(); i++) {
                                JSONObject e = errList.optJSONObject(i);
                                if (e != null && "class_not_found".equalsIgnoreCase(e.optString("type"))) {
                                    String target = !classType.isBlank() ? classType : e.optString("message");
                                    if (!target.isBlank() && !missingClasses.contains(target)) {
                                        missingClasses.add(target);
                                    }
                                }
                            }
                        } else if (!classType.isBlank() && !missingClasses.contains(classType)) {
                            missingClasses.add(classType);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return missingClasses;
    }

    private void diagnoseAndLogNodeErrors(String responseBody) {
        List<String> missing = extractMissingNodeClassesFromErrorResponse(responseBody);
        if (!missing.isEmpty()) {
            logger.warn("⚠️ [ComfyApiClient] ComfyUI server reported missing custom node classes: {}", missing);
        }
    }

    /**
     * Forces ComfyUI to refresh its models list.
     */
    public HttpResponse<String> refreshModels(String comfyUrl, boolean forceReload) throws IOException, InterruptedException {
        String json = de.tki.comfyuicompanion.dto.acl.RefreshModelsAclRequest.of(forceReload).toJson();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(comfyUrl + "/cmfc/refresh-models"))
                .timeout(java.time.Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /**
     * Checks prompt execution history from /history/{promptId}.
     * Returns ImageOutput if an output image is available, or null if not yet ready.
     */
    public ImageOutput fetchPromptHistoryImage(String promptId) throws IOException, InterruptedException {
        return fetchPromptHistoryImage(configService.getComfyUIUrl(), promptId);
    }

    /**
     * Handles the fetch prompt history image operation.
     * @param comfyUrl the comfyUrl
     * @param promptId the promptId
     * @return the ImageOutput result
     * @throws IOException if an error occurs
     * @throws InterruptedException if an error occurs
     */
    public ImageOutput fetchPromptHistoryImage(String comfyUrl, String promptId) throws IOException, InterruptedException {
        HttpRequest histReq = HttpRequest.newBuilder()
                .uri(URI.create(comfyUrl + "/history/" + promptId))
                .GET()
                .build();
        HttpResponse<String> histResp = httpClient.send(histReq, HttpResponse.BodyHandlers.ofString());

        if (histResp.statusCode() == 200) {
            JSONObject histObj = new JSONObject(histResp.body());
            if (histObj.has(promptId)) {
                JSONObject promptHistory = histObj.getJSONObject(promptId);
                JSONObject outputs = promptHistory.optJSONObject("outputs");
                if (outputs != null) {
                    for (String nodeKey : outputs.keySet()) {
                        JSONObject nodeOutputs = outputs.getJSONObject(nodeKey);
                        if (nodeOutputs.has("images")) {
                            JSONArray images = nodeOutputs.getJSONArray("images");
                            if (images.length() > 0) {
                                JSONObject img = images.getJSONObject(0);
                                String filename = img.optString("filename");
                                String subfolder = img.optString("subfolder", "");
                                String type = img.optString("type", "output");
                                return new ImageOutput(filename, subfolder, type);
                            }
                        }
                    }
                }
            }
        }
        return null;
    }

    /**
     * Fetches current queue status from /queue and checks status for promptId.
     */
    public QueueInfo fetchQueueStatus(String promptId) throws IOException, InterruptedException {
        return fetchQueueStatus(configService.getComfyUIUrl(), promptId);
    }

    /**
     * Handles the fetch queue status operation.
     * @param comfyUrl the comfyUrl
     * @param promptId the promptId
     * @return the QueueInfo result
     * @throws IOException if an error occurs
     * @throws InterruptedException if an error occurs
     */
    public QueueInfo fetchQueueStatus(String comfyUrl, String promptId) throws IOException, InterruptedException {
        HttpRequest qReq = HttpRequest.newBuilder()
                .uri(URI.create(comfyUrl + "/queue"))
                .GET()
                .build();
        HttpResponse<String> qResp = httpClient.send(qReq, HttpResponse.BodyHandlers.ofString());
        if (qResp.statusCode() == 200) {
            JSONObject qObj = new JSONObject(qResp.body());
            JSONArray running = qObj.optJSONArray("queue_running");
            JSONArray pending = qObj.optJSONArray("queue_pending");

            if (running != null) {
                for (int i = 0; i < running.length(); i++) {
                    JSONArray item = running.getJSONArray(i);
                    if (item.length() > 1 && promptId.equals(item.getString(1))) {
                        return new QueueInfo(QueueState.RUNNING, 0);
                    }
                }
            }
            if (pending != null) {
                for (int i = 0; i < pending.length(); i++) {
                    JSONArray item = pending.getJSONArray(i);
                    if (item.length() > 1 && promptId.equals(item.getString(1))) {
                        return new QueueInfo(QueueState.PENDING, i + 1);
                    }
                }
            }
        }
        return new QueueInfo(QueueState.UNKNOWN, -1);
            }

    public record ImageOutput(String filename, String subfolder, String type) {}

    public enum QueueState {
        RUNNING, PENDING, UNKNOWN
    }

    public record QueueInfo(QueueState state, int position) {}
}
