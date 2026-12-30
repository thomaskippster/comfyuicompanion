package de.tki.comfyuicompanion.test;

import de.tki.comfyuicompanion.service.IBackupService;
import de.tki.comfyuicompanion.service.IBackupService.BackupInfo;
import de.tki.comfyuicompanion.service.impl.BackupService;
import de.tki.comfyuicompanion.service.impl.ConfigService;
import de.tki.comfyuicompanion.service.impl.EncryptionUtils;
import de.tki.comfyuicompanion.service.impl.PathResolver;

import java.io.File;
import java.util.List;

/**
 * Simple test for the backup/restore functionality.
 * This is a manual test - run it to verify the backup service works.
 */
public class BackupServiceTest {

    public static void main(String[] args) {
        System.out.println("=== Backup Service Test ===\n");

        // Create a minimal ConfigService for testing
        // Note: In real usage, this would be injected by Spring
        ConfigService configService = new ConfigService(new EncryptionUtils(), new PathResolver());
        
        // Create BackupService
        IBackupService backupService = new BackupService(configService);

        // Test 1: List backups (should be empty initially)
        System.out.println("Test 1: List backups");
        List<BackupInfo> backups = backupService.listBackups();
        System.out.println("  Found " + backups.size() + " backups");
        System.out.println("  ✓ PASS\n");

        // Test 2: Create a backup
        System.out.println("Test 2: Create backup");
        try {
            BackupInfo info = backupService.createBackup(true, true, true, true);
            System.out.println("  Created: " + info.filename());
            System.out.println("  Size: " + info.sizeBytes() + " bytes");
            System.out.println("  Timestamp: " + info.timestamp());
            System.out.println("  ✓ PASS\n");

            // Test 3: List backups again (should have 1 now)
            System.out.println("Test 3: List backups after creation");
            backups = backupService.listBackups();
            System.out.println("  Found " + backups.size() + " backups");
            if (backups.size() == 1) {
                System.out.println("  ✓ PASS\n");
            } else {
                System.out.println("  ✗ FAIL: Expected 1 backup\n");
            }

            // Test 4: Restore the backup
            System.out.println("Test 4: Restore backup");
            backupService.restoreBackup(
                    info.id(),
                    info.includesConfig(),
                    info.includesVault(),
                    info.includesWorkflows(),
                    info.includesPromptHistory()
            );
            System.out.println("  ✓ PASS\n");

            // Test 5: Delete the backup
            System.out.println("Test 5: Delete backup");
            backupService.deleteBackup(info.id());
            System.out.println("  ✓ PASS\n");

            // Test 6: List backups (should be empty again)
            System.out.println("Test 6: List backups after deletion");
            backups = backupService.listBackups();
            System.out.println("  Found " + backups.size() + " backups");
            if (backups.size() == 0) {
                System.out.println("  ✓ PASS\n");
            } else {
                System.out.println("  ✗ FAIL: Expected 0 backups\n");
            }

        } catch (Exception e) {
            System.out.println("  ✗ FAIL: " + e.getMessage());
            e.printStackTrace();
        }

        System.out.println("=== Test Complete ===");
    }
}