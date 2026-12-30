package de.tki.comfyuicompanion.service;

import java.io.File;
import java.util.List;

/**
 * Service for creating and restoring full application backups.
 * Backups include config, vault, workflows, and optionally prompt history.
 */
public interface IBackupService {

    /**
     * Metadata about a backup archive.
     */
    record BackupInfo(
        String id,
        String filename,
        long timestamp,
        long sizeBytes,
        boolean includesConfig,
        boolean includesVault,
        boolean includesWorkflows,
        boolean includesPromptHistory
    ) {}

    /**
     * Creates a new backup archive.
     *
     * @param includeConfig include app_settings.json
     * @param includeVault include settings.vault (encrypted)
     * @param includeWorkflows include user_workflows directory
     * @param includePromptHistory include prompt history
     * @return the created backup info
     * @throws Exception if backup creation fails
     */
    BackupInfo createBackup(boolean includeConfig, boolean includeVault, 
                           boolean includeWorkflows, boolean includePromptHistory) throws Exception;

    /**
     * Lists all available backups.
     *
     * @return list of backup info, sorted by timestamp (newest first)
     */
    List<BackupInfo> listBackups();

    /**
     * Restores from a backup archive.
     *
     * @param backupId the backup to restore
     * @param restoreConfig restore app_settings.json
     * @param restoreVault restore settings.vault
     * @param restoreWorkflows restore user_workflows
     * @param restorePromptHistory restore prompt history
     * @throws Exception if restore fails
     */
    void restoreBackup(String backupId, boolean restoreConfig, boolean restoreVault,
                      boolean restoreWorkflows, boolean restorePromptHistory) throws Exception;

    /**
     * Deletes a backup archive.
     *
     * @param backupId the backup to delete
     * @throws Exception if deletion fails
     */
    void deleteBackup(String backupId) throws Exception;

    /**
     * Gets the backups directory.
     *
     * @return the backups directory
     */
    File getBackupsDirectory();
}