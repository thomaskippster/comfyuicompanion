package de.tki.comfyuicompanion.service.impl;

import de.tki.comfyuicompanion.service.IBackupService;
import de.tki.comfyuicompanion.service.IConfigService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Implementation of IBackupService using ZIP archives.
 */
@Service
public class BackupService implements IBackupService {
    private static final Logger logger = LoggerFactory.getLogger(BackupService.class);
    private static final DateTimeFormatter TIMESTAMP_FORMAT = 
        DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").withZone(ZoneId.systemDefault());
    private static final String BACKUP_DIR_NAME = "backups";
    private static final String BACKUP_FILE_EXTENSION = ".zip";
    private static final String MANIFEST_FILE = "backup_manifest.json";

    private final IConfigService configService;

    public BackupService(IConfigService configService) {
        this.configService = configService;
    }

    @Override
    public BackupInfo createBackup(boolean includeConfig, boolean includeVault,
                                   boolean includeWorkflows, boolean includePromptHistory) throws Exception {
        File backupsDir = getBackupsDirectory();
        if (!backupsDir.exists()) {
            backupsDir.mkdirs();
        }

        String backupId = UUID.randomUUID().toString();
        String timestamp = TIMESTAMP_FORMAT.format(Instant.now());
        String filename = "backup_" + timestamp + "_" + backupId.substring(0, 8) + BACKUP_FILE_EXTENSION;
        File backupFile = new File(backupsDir, filename);

        logger.info("Creating backup {} (config={}, vault={}, workflows={}, history={})",
            filename, includeConfig, includeVault, includeWorkflows, includePromptHistory);

        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(backupFile))) {
            // Add manifest
            String manifest = createManifest(includeConfig, includeVault, includeWorkflows, includePromptHistory);
            zos.putNextEntry(new ZipEntry(MANIFEST_FILE));
            zos.write(manifest.getBytes());
            zos.closeEntry();

            // Add config
            if (includeConfig) {
                File configFile = configService.getFileInAppData("app_settings.json");
                if (configFile.exists()) {
                    addToZip(zos, configFile, "config/app_settings.json");
                    logger.debug("Added config file: {}", configFile.getAbsolutePath());
                }
            }

            // Add vault
            if (includeVault) {
                File vaultFile = configService.getFileInAppData("settings.vault");
                if (vaultFile.exists()) {
                    addToZip(zos, vaultFile, "vault/settings.vault");
                    logger.debug("Added vault file: {}", vaultFile.getAbsolutePath());
                }
            }

            // Add workflows
            if (includeWorkflows) {
                File workflowsDir = configService.getUserWorkflowsDir();
                if (workflowsDir.exists() && workflowsDir.isDirectory()) {
                    addDirectoryToZip(zos, workflowsDir, "workflows");
                    logger.debug("Added workflows directory: {}", workflowsDir.getAbsolutePath());
                }
            }

            // Add prompt history
            if (includePromptHistory) {
                File historyFile = configService.getFileInAppData("prompt_history.json");
                if (historyFile.exists()) {
                    addToZip(zos, historyFile, "history/prompt_history.json");
                    logger.debug("Added prompt history: {}", historyFile.getAbsolutePath());
                }
            }

        } catch (IOException e) {
            logger.error("Failed to create backup {}", filename, e);
            backupFile.delete();
            throw new Exception("Backup creation failed: " + e.getMessage(), e);
        }

        long sizeBytes = backupFile.length();
        logger.info("Backup created successfully: {} ({} bytes)", filename, sizeBytes);

        return new BackupInfo(
            backupId,
            filename,
            Instant.now().toEpochMilli(),
            sizeBytes,
            includeConfig,
            includeVault,
            includeWorkflows,
            includePromptHistory
        );
    }

    @Override
    public List<BackupInfo> listBackups() {
        File backupsDir = getBackupsDirectory();
        if (!backupsDir.exists()) {
            return new ArrayList<>();
        }

        File[] backupFiles = backupsDir.listFiles((dir, name) -> name.endsWith(BACKUP_FILE_EXTENSION));
        if (backupFiles == null || backupFiles.length == 0) {
            return new ArrayList<>();
        }

        List<BackupInfo> backups = new ArrayList<>();
        for (File file : backupFiles) {
            try (ZipFile zip = new ZipFile(file)) {
                ZipEntry manifestEntry = zip.getEntry(MANIFEST_FILE);
                if (manifestEntry != null) {
                    String manifest = new String(zip.getInputStream(manifestEntry).readAllBytes());
                    BackupInfo info = parseManifest(manifest, file);
                    if (info != null) {
                        backups.add(info);
                    }
                }
            } catch (IOException e) {
                logger.warn("Failed to read backup manifest from {}: {}", file.getName(), e.getMessage());
            }
        }

        // Sort by timestamp, newest first
        backups.sort(Comparator.comparingLong(BackupInfo::timestamp).reversed());
        return backups;
    }

    @Override
    public void restoreBackup(String backupId, boolean restoreConfig, boolean restoreVault,
                             boolean restoreWorkflows, boolean restorePromptHistory) throws Exception {
        File backupsDir = getBackupsDirectory();
        File[] backupFiles = backupsDir.listFiles((dir, name) -> name.contains(backupId));
        
        if (backupFiles == null || backupFiles.length == 0) {
            throw new Exception("Backup not found: " + backupId);
        }

        File backupFile = backupFiles[0];
        logger.info("Restoring from backup {} (config={}, vault={}, workflows={}, history={})",
            backupFile.getName(), restoreConfig, restoreVault, restoreWorkflows, restorePromptHistory);

        try (ZipFile zip = new ZipFile(backupFile)) {
            // Restore config
            if (restoreConfig) {
                ZipEntry configEntry = zip.getEntry("config/app_settings.json");
                if (configEntry != null) {
                    File configFile = configService.getFileInAppData("app_settings.json");
                    extractEntry(zip, configEntry, configFile);
                    logger.info("Restored config: {}", configFile.getAbsolutePath());
                }
            }

            // Restore vault
            if (restoreVault) {
                ZipEntry vaultEntry = zip.getEntry("vault/settings.vault");
                if (vaultEntry != null) {
                    File vaultFile = configService.getFileInAppData("settings.vault");
                    extractEntry(zip, vaultEntry, vaultFile);
                    logger.info("Restored vault: {}", vaultFile.getAbsolutePath());
                }
            }

            // Restore workflows
            if (restoreWorkflows) {
                File workflowsDir = configService.getUserWorkflowsDir();
                restoreDirectoryFromZip(zip, "workflows", workflowsDir);
                logger.info("Restored workflows to: {}", workflowsDir.getAbsolutePath());
            }

            // Restore prompt history
            if (restorePromptHistory) {
                ZipEntry historyEntry = zip.getEntry("history/prompt_history.json");
                if (historyEntry != null) {
                    File historyFile = configService.getFileInAppData("prompt_history.json");
                    extractEntry(zip, historyEntry, historyFile);
                    logger.info("Restored prompt history: {}", historyFile.getAbsolutePath());
                }
            }

        } catch (IOException e) {
            logger.error("Failed to restore from backup {}", backupFile.getName(), e);
            throw new Exception("Restore failed: " + e.getMessage(), e);
        }

        logger.info("Restore completed successfully");
    }

    @Override
    public void deleteBackup(String backupId) throws Exception {
        File backupsDir = getBackupsDirectory();
        File[] backupFiles = backupsDir.listFiles((dir, name) -> name.contains(backupId));
        
        if (backupFiles == null || backupFiles.length == 0) {
            throw new Exception("Backup not found: " + backupId);
        }

        File backupFile = backupFiles[0];
        if (backupFile.delete()) {
            logger.info("Deleted backup: {}", backupFile.getName());
        } else {
            throw new Exception("Failed to delete backup: " + backupFile.getName());
        }
    }

    @Override
    public File getBackupsDirectory() {
        return configService.getFileInAppData(BACKUP_DIR_NAME);
    }

    // ========================================
    // Helper methods
    // ========================================

    private String createManifest(boolean includeConfig, boolean includeVault,
                                 boolean includeWorkflows, boolean includePromptHistory) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"version\": 1,\n");
        sb.append("  \"timestamp\": ").append(Instant.now().toEpochMilli()).append(",\n");
        sb.append("  \"includes\": {\n");
        sb.append("    \"config\": ").append(includeConfig).append(",\n");
        sb.append("    \"vault\": ").append(includeVault).append(",\n");
        sb.append("    \"workflows\": ").append(includeWorkflows).append(",\n");
        sb.append("    \"promptHistory\": ").append(includePromptHistory).append("\n");
        sb.append("  }\n");
        sb.append("}");
        return sb.toString();
    }

    private BackupInfo parseManifest(String manifest, File backupFile) {
        try {
            // Simple parsing without JSON library for now
            boolean includesConfig = manifest.contains("\"config\": true");
            boolean includesVault = manifest.contains("\"vault\": true");
            boolean includesWorkflows = manifest.contains("\"workflows\": true");
            boolean includesPromptHistory = manifest.contains("\"promptHistory\": true");

            // Extract timestamp from filename
            String filename = backupFile.getName();
            String timestampStr = filename.substring(7, 21); // backup_YYYYMMDD_HHMMSS_...
            long timestamp = Instant.now().toEpochMilli(); // Fallback
            try {
                java.time.LocalDateTime ldt = java.time.LocalDateTime.parse(
                    timestampStr, 
                    DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
                );
                timestamp = ldt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            } catch (Exception e) {
                logger.debug("Could not parse timestamp from filename: {}", filename);
            }

            String backupId = filename.substring(filename.lastIndexOf('_') + 1, filename.lastIndexOf('.'));
            
            return new BackupInfo(
                backupId,
                filename,
                timestamp,
                backupFile.length(),
                includesConfig,
                includesVault,
                includesWorkflows,
                includesPromptHistory
            );
        } catch (Exception e) {
            logger.warn("Failed to parse manifest: {}", e.getMessage());
            return null;
        }
    }

    private void addToZip(ZipOutputStream zos, File file, String entryName) throws IOException {
        zos.putNextEntry(new ZipEntry(entryName));
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int len;
            while ((len = fis.read(buffer)) > 0) {
                zos.write(buffer, 0, len);
            }
        }
        zos.closeEntry();
    }

    private void addDirectoryToZip(ZipOutputStream zos, File dir, String baseEntryName) throws IOException {
        File[] files = dir.listFiles();
        if (files == null) return;

        for (File file : files) {
            String entryName = baseEntryName + "/" + file.getName();
            if (file.isDirectory()) {
                addDirectoryToZip(zos, file, entryName);
            } else {
                addToZip(zos, file, entryName);
            }
        }
    }

    private void extractEntry(ZipFile zip, ZipEntry entry, File target) throws IOException {
        target.getParentFile().mkdirs();
        try (var is = zip.getInputStream(entry);
             var os = new FileOutputStream(target)) {
            is.transferTo(os);
        }
    }

    private void restoreDirectoryFromZip(ZipFile zip, String prefix, File targetDir) throws IOException {
        targetDir.mkdirs();
        
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (entry.getName().startsWith(prefix + "/")) {
                String relativePath = entry.getName().substring(prefix.length() + 1);
                File target = new File(targetDir, relativePath);
                
                if (entry.isDirectory()) {
                    target.mkdirs();
                } else {
                    extractEntry(zip, entry, target);
                }
            }
        }
    }
}