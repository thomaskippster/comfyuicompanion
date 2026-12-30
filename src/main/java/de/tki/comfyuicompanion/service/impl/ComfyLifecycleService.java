package de.tki.comfyuicompanion.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import de.tki.comfyuicompanion.service.IComfyLifecycleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import de.tki.comfyuicompanion.client.CompanionHttpClients;

@Service
/**
 * Represents the comfy lifecycle service class.
 */
public class ComfyLifecycleService implements IComfyLifecycleService {
    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(ComfyLifecycleService.class);

    private final ConfigService configService;
    private final ProfileManager profileManager;
    private final EnvironmentBootstrapperImpl bootstrapper;
    private final ComfyProcessController processController;
    private final de.tki.comfyuicompanion.service.IDownloadManager downloadManager;

    private volatile Process comfyProcess;
    private final AtomicReference<String> status = new AtomicReference<>("Stopped");
    private final java.util.concurrent.atomic.AtomicBoolean stopping = new java.util.concurrent.atomic.AtomicBoolean(false);
    private final java.util.concurrent.atomic.AtomicBoolean browserLaunched = new java.util.concurrent.atomic.AtomicBoolean(false);
    private final HttpClient httpClient = CompanionHttpClients.builder().connectTimeout(Duration.ofMillis(500)).build();
    private volatile Runnable onBrowserLaunched;
    private final java.util.concurrent.atomic.AtomicBoolean guiLineShown = new java.util.concurrent.atomic.AtomicBoolean(false);

    public ComfyLifecycleService() {
        this(null, null, null, null, null);
    }

    @Autowired
    public ComfyLifecycleService(
            @Autowired(required = false) ConfigService configService,
            @Autowired(required = false) ProfileManager profileManager,
            @Autowired(required = false) EnvironmentBootstrapperImpl bootstrapper,
            @Autowired(required = false) @org.springframework.context.annotation.Lazy ComfyProcessController processController,
            @Autowired(required = false) @org.springframework.context.annotation.Lazy de.tki.comfyuicompanion.service.IDownloadManager downloadManager) {
        this.configService = configService;
        this.profileManager = profileManager;
        this.bootstrapper = bootstrapper;
        this.processController = processController;
        this.downloadManager = downloadManager;
    }

    @Override
    public void setOnBrowserLaunched(Runnable callback) {
        this.onBrowserLaunched = callback;
    }

    @Override
    public synchronized void start() {
        if (isRunning()) {
            status.set("Already Running");
            return;
        }

        try {
            status.set("Starting...");
            guiLineShown.set(false);
            
            // Clean any orphaned process using the target port first to prevent port/DB locks
            killProcessOnPort();
            
            // Try to resolve the active launch profile
            String activeProfileId = configService.getActiveProfile();
            de.tki.comfyuicompanion.domain.LaunchProfile activeProfile = null;
            if (activeProfileId != null && !activeProfileId.isEmpty()) {
                activeProfile = profileManager.loadProfiles().stream()
                        .filter(p -> p.id().equals(activeProfileId))
                        .findFirst().orElse(null);
            }
            if (activeProfile == null) {
                java.util.List<de.tki.comfyuicompanion.domain.LaunchProfile> profiles = profileManager.loadProfiles();
                if (!profiles.isEmpty()) {
                    activeProfile = profiles.get(0);
                }
            }

            if (activeProfile != null) {
                String comfyPath = configService.getComfyUIPath();
                String pythonPath = configService.getPythonPath();
                
                logger.info("🚀 [Lifecycle] Starting ComfyUI via processController with profile: " + activeProfile.name());
                
                java.io.File logFile = new java.io.File("comfyui.log");
                try {
                    // Truncate/create log file
                    java.nio.file.Files.writeString(logFile.toPath(), "", java.nio.charset.StandardCharsets.UTF_8);
                } catch (java.io.IOException ignored) {
            logger.debug("Ignored non-fatal exception: {}", ignored.getMessage());
        }

                final de.tki.comfyuicompanion.domain.LaunchProfile finalProfile = activeProfile;
                processController.start(finalProfile, java.nio.file.Paths.get(comfyPath), pythonPath, log -> {
                    if (log.contains("To see the GUI go to:")) {
                        guiLineShown.set(true);
                    }
                    // Append log to comfyui.log
                    try {
                        java.nio.file.Files.writeString(
                            logFile.toPath(), 
                            log + "\n", 
                            java.nio.charset.StandardCharsets.UTF_8, 
                            java.nio.file.StandardOpenOption.CREATE, 
                            java.nio.file.StandardOpenOption.APPEND
                        );
                    } catch (java.io.IOException ignored) {
            logger.debug("Ignored non-fatal exception: {}", ignored.getMessage());
        }
                }).thenAccept(exitCode -> {
                    status.set("Stopped (Exit Code: " + exitCode + ")");
                });

                // Monitor for readiness and launch browser
                Thread.ofVirtual().name("comfy-readiness-monitor").start(() -> {
                    try { Thread.sleep(3000); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); return; }
                    boolean launched = false;
                    while (!launched && isRunning()) {
                        if (isHealthy()) {
                            String url = configService.getComfyUIUrl();
                            if (browserLaunched.compareAndSet(false, true)) {
                                if (configService == null || !configService.isHideComfyUI()) {
                                    logger.info("🌐 [Lifecycle] Health check passed. Launching browser: " + url);
                                    try {
                                        if (java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.BROWSE)) {
                                            java.awt.Desktop.getDesktop().browse(new java.net.URI(url));
                                        } else {
                                            ProcessBuilder pb = de.tki.comfyuicompanion.util.PlatformUtils.isWindows()
                                                    ? new ProcessBuilder("cmd", "/c", "start", url)
                                                    : new ProcessBuilder("xdg-open", url);
                                            logger.info("🌐 [Lifecycle] Desktop API not supported. Executing command for: " + url);
                                            Process p = pb.start();
                                            if (p.waitFor() != 0) {
                                                logger.error("⚠️ [Lifecycle] Browser launch process failed with exit code: " + p.exitValue());
                                            }
                                        }
                                    } catch (Exception e) {
                                        logger.error("❌ [Lifecycle] Failed to open browser: {}", e.getMessage(), e);
                                    }
                                } else {
                                    logger.info("🌐 [Lifecycle] Health check passed. Web browser launch skipped (Hide ComfyUI Web Client / Replacement Mode is active).");
                                }
                                if (onBrowserLaunched != null) {
                                    onBrowserLaunched.run();
                                }
                            } else {
                                logger.info("🌐 [Lifecycle] Health check passed. Browser already handled during this application run.");
                                if (onBrowserLaunched != null) {
                                    onBrowserLaunched.run();
                                }
                            }
                            launched = true;
                            triggerBrowserRefresh();
                        }
                        try { Thread.sleep(2000); } catch (InterruptedException e) { break; }
                    }
                });

                status.set("Running (via Controller)");
            } else {
                status.set("Error: No launch profile found to start ComfyUI.");
            }
        } catch (Exception e) {
            logger.error("❌ [Lifecycle] Error starting ComfyUI: {}", e.getMessage(), e);
            status.set("Error: " + e.getMessage());
        }
    }

    @Override
    public synchronized void stop() {
        if (stopping.getAndSet(true)) {
            return;
        }
        try {
            status.set("Stopping...");
            guiLineShown.set(false);
            
            // 1. Kill internal process if managed
            if (comfyProcess != null) {
                try {
                    comfyProcess.descendants().forEach(ProcessHandle::destroyForcibly);
                    comfyProcess.destroyForcibly();
                    comfyProcess.waitFor(5, java.util.concurrent.TimeUnit.SECONDS);
                } catch (Exception ignored) {
            logger.debug("Ignored non-fatal exception: {}", ignored.getMessage());
        }
                comfyProcess = null;
            }
            browserLaunched.set(false);

            // 2. Kill the other controller if running
            try {
                processController.stop();
            } catch (Exception e) {
                logger.error("Failed to stop processController: " + e.getMessage());
            }

            // 3. Kill by port fallback (for external/orphaned instances)
            killProcessOnPort();
            
            status.set("Stopped");
        } finally {
            stopping.set(false);
        }
    }

    private void killProcessOnPort() {
        try {
            String url = configService.getComfyUIUrl();
            int port = 8188;
            try {
                port = Integer.parseInt(url.substring(url.lastIndexOf(":") + 1));
            } catch (Exception ignored) {
            logger.debug("Ignored non-fatal exception: {}", ignored.getMessage());
        }

            if (de.tki.comfyuicompanion.util.PlatformUtils.isWindows()) {
                // Find PID on port and kill it
                Process p = new ProcessBuilder("cmd.exe", "/c", "netstat -ano").start();
                try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream(), java.nio.charset.StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String upper = line.toUpperCase();
                        if (line.contains(":" + port) && (upper.contains("LISTENING") || upper.contains("ABH") || upper.contains("ESCUCHANDO") || upper.contains("L'ECOUTE") || line.contains("0.0.0.0:0") || line.contains("[::]:0"))) {
                            String[] parts = line.trim().split("\\s+");
                            if (parts.length > 0) {
                                try {
                                    long pid = Long.parseLong(parts[parts.length - 1]);
                                    if (pid != ProcessHandle.current().pid() && pid > 0) {
                                        ProcessHandle.of(pid).ifPresent(ProcessHandle::destroyForcibly);
                                        try {
                                            new ProcessBuilder("taskkill", "/F", "/PID", String.valueOf(pid), "/T").start();
                                        } catch (Exception ignored) {
                                            logger.debug("Ignored non-fatal exception: {}", ignored.getMessage());
                                        }
                                        logger.info("💀 Killed process " + pid + " listening on port " + port);
                                    }
                                } catch (NumberFormatException ignored) {
                                    logger.trace("Invalid numeric format: {}", ignored.getMessage());
                                }
                            }
                        }
                    }
                }
                // ALSO KILL WSL INSTANCES RUNNING ON PORT OR main.py
                try {
                    new ProcessBuilder("wsl", "pkill", "-f", "main.py").start();
                    new ProcessBuilder("wsl", "fuser", "-k", port + "/tcp").start();
                } catch (Exception ignored) {
                    logger.debug("Ignored non-fatal exception: {}", ignored.getMessage());
                }
            } else {
                // Linux/Mac fallback
                try {
                    new ProcessBuilder("sh", "-c", "fuser -k " + port + "/tcp || (command -v lsof >/dev/null 2>&1 && lsof -ti:" + port + " | xargs kill -9)").start();
                } catch (Exception ignored) {
                    logger.debug("Ignored non-fatal exception: {}", ignored.getMessage());
                }
            }
            // Sleep a small duration to allow OS to release port & file locks
            try { Thread.sleep(1000); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
        } catch (Exception e) {
            logger.error("Failed to kill process on port: " + e.getMessage());
        }
    }

    @Override
    public void restart() {
        stop();
        try { Thread.sleep(2000); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
        
        // Reload extra paths in case they were changed before restart
        configService.loadExtraModelPaths();
        
        start();
        
        // Optional: Wait for health check in background
        Thread.ofVirtual().name("comfy-restart-poller").start(() -> {
            status.set("Restarting (Waiting for API...)");
            for (int i = 0; i < 30; i++) { // Wait up to 30 seconds
                if (isHealthy()) {
                    status.set("Running & Healthy");
                    return;
                }
                try { Thread.sleep(1000); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); return; }
            }
            status.set("Running (Healthy Check Timeout)");
        });
    }

    @Override
    public String getStatus() {
        String current = status.get();
        if (current.startsWith("Stopped") || current.startsWith("Error")) {
            if (isHealthy()) {
                return "Running (External Instance)";
            }
        }
        return current;
    }

    @Override
    public boolean isGuiLineShown() {
        return guiLineShown.get();
    }

    @Override
    public boolean isProcessAlive() {
        return comfyProcess != null && comfyProcess.isAlive();
    }

    @Override
    public boolean isRunning() {
        return isProcessAlive() || processController.isProcessAlive() || isHealthy();
    }

    @Override
    public boolean isStopping() {
        return stopping.get() || (processController != null && processController.isStopping());
    }

    @Override
    public boolean isHealthy() {
        String url = configService.getComfyUIUrl();
        if (url == null || url.isEmpty()) return false;
        
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url + "/system_stats"))
                    .timeout(Duration.ofMillis(1000))
                    .GET().build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            boolean ok = response.statusCode() == 200;
            if (!ok) logger.info("⚠️ [Lifecycle] Health check returned code " + response.statusCode() + " for " + url);
            return ok;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public synchronized void fixSetup() {
        status.set("Fixing setup...");
        stop();
        
        String workingDir = configService.getComfyWorkingDir();
        if (workingDir == null || workingDir.isEmpty()) {
            status.set("Error: No working dir defined for fix");
            return;
        }

        try {
            java.nio.file.Path path = de.tki.comfyuicompanion.util.PathGuard.safeCommandLinePath(workingDir);
            java.nio.file.Path parent = path.getParent() != null ? path.getParent() : path;
            java.nio.file.Path backup = parent.resolve(path.getFileName().toString() + "_backup_" + System.currentTimeMillis()).normalize();
            
            if (java.nio.file.Files.exists(path)) {
                java.nio.file.Files.move(path, backup);
                logger.info("🔧 [Lifecycle] Moved old installation to " + backup);
            }

            // Re-bootstrap
            java.nio.file.Files.createDirectories(path);
            bootstrapper.cloneComfyUI(path, msg -> logger.info("🔧 [Bootstrap] {}", msg))
                .thenCompose(v -> bootstrapper.downloadAndExtractPortablePython(path, msg -> logger.info("🔧 [Bootstrap] {}", msg)))
                .thenCompose(py -> bootstrapper.installPip(py, msg -> logger.info("🔧 [Bootstrap] {}", msg))
                    .thenCompose(v2 -> bootstrapper.installRequirements(py, path, msg -> logger.info("🔧 [Bootstrap] {}", msg))))
                .thenRun(() -> {
                    status.set("Fix completed, restarting...");
                    start();
                })
                .exceptionally(e -> {
                    logger.error("❌ [Lifecycle] Error during fix: {}", e.getMessage(), e);
                    status.set("Error during fix: " + e.getMessage());
                    return null;
                });

        } catch (IOException e) {
            logger.error("❌ [Lifecycle] Error during fix operation: {}", e.getMessage(), e);
            status.set("Error: " + e.getMessage());
        }
    }

    private void triggerBrowserRefresh() {
        Thread.ofVirtual().name("comfy-browser-refresh").start(() -> {
            try {
                Thread.sleep(1500);
                logger.info("🔄 [Lifecycle] Forcing browser refresh via ComfyUI bridge...");
                downloadManager.notifyComfyUI(true);
            } catch (Exception e) {
                logger.error("⚠️ [Lifecycle] Failed to force browser refresh: " + e.getMessage());
            }
        });
    }
}
