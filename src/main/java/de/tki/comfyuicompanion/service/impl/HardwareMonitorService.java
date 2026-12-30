package de.tki.comfyuicompanion.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Periodically queries system resource utilization (CPU, RAM, NVIDIA GPU/VRAM)
 * and dispatches statistics to registered UI callbacks.
 */
@Service
/**
 * Represents the hardware monitor service class.
 */
public class HardwareMonitorService {

    private static final Logger logger = LoggerFactory.getLogger(HardwareMonitorService.class);

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(
            Thread.ofVirtual().name("HardwareMonitorThread-", 1).factory()
    );
    private final AtomicBoolean polling = new AtomicBoolean(false);

    private volatile double cpuLoad = 0.0;
    private volatile long ramUsed = 0L;
    private volatile long ramTotal = 0L;
    
    private volatile String gpuName = "N/A";
    private volatile int gpuUtilization = 0;
    private volatile long vramUsed = 0L;
    private volatile long vramTotal = 0L;
    private volatile boolean hasNvidia = false;
    private static volatile long lastKnownVramBytes = 0L;
    private static volatile String lastKnownGpuName = "N/A";

    public static class HardwareStats {
        public double cpuLoad;
        public long ramUsed;
        public long ramTotal;
        public String gpuName;
        public int gpuUtilization;
        public long vramUsed;
        public long vramTotal;
        public boolean hasNvidia;
    }

    private final ProcessTracker processTracker;

    public HardwareMonitorService() {
        this(null);
    }

    @Autowired
    public HardwareMonitorService(@Autowired(required = false) ProcessTracker processTracker) {
        this.processTracker = processTracker;
    }

    /**
     * Handles the start operation.
     * @param callback the callback
     */
    public void start(Consumer<HardwareStats> callback) {
        scheduler.scheduleAtFixedRate(() -> {
            if (!polling.compareAndSet(false, true)) {
                return;
            }
            try {
                queryCpuAndRam();
                queryNvidiaGpu();
                
                HardwareStats stats = new HardwareStats();
                stats.cpuLoad = this.cpuLoad;
                stats.ramUsed = this.ramUsed;
                stats.ramTotal = this.ramTotal;
                stats.gpuName = this.gpuName;
                stats.gpuUtilization = this.gpuUtilization;
                stats.vramUsed = this.vramUsed;
                stats.vramTotal = this.vramTotal;
                stats.hasNvidia = this.hasNvidia;
                if (this.vramTotal > 0) lastKnownVramBytes = this.vramTotal;
                if (this.gpuName != null && !"N/A".equals(this.gpuName)) lastKnownGpuName = this.gpuName;

                callback.accept(stats);
            } catch (Exception e) {
                logger.debug("Background hardware polling encountered an error: {}", e.getMessage());
            } finally {
                polling.set(false);
            }
        }, 0, 2, TimeUnit.SECONDS);
    }

    /**
     * Handles the stop operation.
     */
    public void stop() {
        scheduler.shutdown();
    }

    private void queryCpuAndRam() {
        try {
            java.lang.management.OperatingSystemMXBean osBean = ManagementFactory.getOperatingSystemMXBean();
            if (osBean instanceof com.sun.management.OperatingSystemMXBean sunBean) {
                this.cpuLoad = sunBean.getCpuLoad() * 100.0;
                long total = sunBean.getTotalMemorySize();
                long free = sunBean.getFreeMemorySize();
                this.ramTotal = total;
                this.ramUsed = total - free;
            }
        } catch (Exception e) {
            logger.trace("Failed to query CPU/RAM via MXBean: {}", e.getMessage());
        }
    }

    private int nvidiaFailCount = 0;
    private long lastNvidiaCheck = 0;

    private void queryNvidiaGpu() {
        long now = System.currentTimeMillis();
        if (nvidiaFailCount >= 5 && (now - lastNvidiaCheck < 30000)) {
            queryFallbackGpu();
            return;
        }
        lastNvidiaCheck = now;

        try {
            ProcessBuilder pb = new ProcessBuilder("nvidia-smi", "--query-gpu=name,utilization.gpu,memory.used,memory.total", "--format=csv,noheader,nounits");
            pb.redirectError(ProcessBuilder.Redirect.DISCARD);
            
            Process p = processTracker != null ? processTracker.start(pb) : pb.start();
            try {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line = reader.readLine();
                    if (line != null && !line.trim().isEmpty()) {
                        String[] parts = line.split(",");
                        if (parts.length >= 4) {
                            this.gpuName = parts[0].trim();
                            this.gpuUtilization = Integer.parseInt(parts[1].trim());
                            this.vramUsed = Long.parseLong(parts[2].trim()) * 1024L * 1024L;
                            this.vramTotal = Long.parseLong(parts[3].trim()) * 1024L * 1024L;
                            this.hasNvidia = true;
                            this.nvidiaFailCount = 0;
                            return;
                        }
                    }
                }
                p.waitFor(2, TimeUnit.SECONDS);
            } finally {
                if (p.isAlive()) {
                    p.destroyForcibly();
                }
            }
        } catch (Exception e) {
            logger.trace("NVIDIA GPU query via nvidia-smi failed (expected if non-NVIDIA): {}", e.getMessage());
        }
        this.hasNvidia = false;
        this.nvidiaFailCount++;
        queryFallbackGpu();
    }

    private boolean fallbackInitialized = false;

    private void queryFallbackGpu() {
        if (fallbackInitialized) return;
        fallbackInitialized = true;
        
        try {
            String os = System.getProperty("os.name").toLowerCase();
            if (os.contains("win")) {
                ProcessBuilder pb = new ProcessBuilder("powershell", "-Command", 
                    "Get-CimInstance Win32_VideoController | Sort-Object AdapterRAM -Descending | Select-Object -First 1 -ExpandProperty Name");
                Process p = processTracker != null ? processTracker.start(pb) : pb.start();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line = reader.readLine();
                    if (line != null && !line.trim().isEmpty()) {
                        this.gpuName = line.trim();
                    }
                }
                p.waitFor(3, TimeUnit.SECONDS);

                pb = new ProcessBuilder("powershell", "-Command", 
                    "Get-CimInstance Win32_VideoController | Sort-Object AdapterRAM -Descending | Select-Object -First 1 -ExpandProperty AdapterRAM");
                p = processTracker != null ? processTracker.start(pb) : pb.start();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line = reader.readLine();
                    if (line != null && !line.trim().isEmpty()) {
                        try {
                            this.vramTotal = Long.parseLong(line.trim());
                        } catch (NumberFormatException nfe) {
                            logger.trace("Unable to parse AdapterRAM: {}", line);
                        }
                    }
                }
                p.waitFor(3, TimeUnit.SECONDS);
            } else if (os.contains("mac")) {
                ProcessBuilder pb = new ProcessBuilder("sh", "-c", "system_profiler SPDisplaysDataType | grep 'Chipset Model'");
                Process p = processTracker != null ? processTracker.start(pb) : pb.start();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line = reader.readLine();
                    if (line != null && line.contains(":")) {
                        this.gpuName = line.substring(line.indexOf(":") + 1).trim();
                    }
                }
                p.waitFor(3, TimeUnit.SECONDS);
            } else {
                ProcessBuilder pb = new ProcessBuilder("sh", "-c", "lspci | grep -i -E 'vga|3d'");
                Process p = processTracker != null ? processTracker.start(pb) : pb.start();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line = reader.readLine();
                    if (line != null && line.contains(":")) {
                        this.gpuName = line.substring(line.lastIndexOf(":") + 1).trim();
                    }
                }
                p.waitFor(3, TimeUnit.SECONDS);
            }
        } catch (Exception e) {
            logger.debug("Fallback GPU query failed: {}", e.getMessage());
        }
    }

    /**
     * Returns the most recently observed total VRAM in bytes.
     *
     * @return total VRAM in bytes
     */
    public synchronized long getVramBytes() {
        if (vramTotal == 0 && !hasNvidia) {
            queryNvidiaGpu();
        }
        if (vramTotal > 0) {
            lastKnownVramBytes = vramTotal;
        }
        return vramTotal;
    }

    /**
     * Returns the GPU model name as last reported by the monitor.
     *
     * @return GPU model name
     */
    public synchronized String getGpuName() {
        if (vramTotal == 0 && !hasNvidia) {
            queryNvidiaGpu();
        }
        if (gpuName != null && !"N/A".equals(gpuName)) {
            lastKnownGpuName = gpuName;
        }
        return gpuName;
    }

    /**
     * Returns the last cached total GPU VRAM in bytes without blocking on external process calls.
     *
     * @return cached total GPU VRAM in bytes
     */
    public static long getLastKnownVramBytes() {
        return lastKnownVramBytes;
    }

    /**
     * Returns the last cached GPU model name without blocking on external process calls.
     *
     * @return cached GPU model name
     */
    public static String getLastKnownGpuName() {
        return lastKnownGpuName;
    }
}
