package de.tki.comfyuicompanion.ui.dialog;

import de.tki.comfyuicompanion.service.IBackupService;
import de.tki.comfyuicompanion.service.IBackupService.BackupInfo;
import de.tki.comfyuicompanion.ui.StandardDialog;
import de.tki.comfyuicompanion.ui.icons.AppIcon;
import de.tki.comfyuicompanion.ui.icons.SvgIconFactory;
import de.tki.comfyuicompanion.ui.theme.DesignTokens;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Interactive dialog for managing full application backups and restores.
 * Backups include config, vault, workflows, and prompt history.
 */
public class BackupRestoreDialog extends StandardDialog {

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private final IBackupService backupService;
    private final DefaultTableModel tableModel;
    private final JTable table;
    private final JTextArea logArea;
    private final JCheckBox chkConfig;
    private final JCheckBox chkVault;
    private final JCheckBox chkWorkflows;
    private final JCheckBox chkHistory;
    private final JButton btnCreate;
    private final JButton btnRestore;
    private final JButton btnDelete;

    private List<BackupInfo> backups = new ArrayList<>();

    /**
     * Constructs a new BackupRestoreDialog.
     *
     * @param owner parent frame
     * @param backupService service for creating and restoring backups
     */
    public BackupRestoreDialog(Frame owner, IBackupService backupService) {
        super(owner, "Backup & Restore");
        this.backupService = backupService;

        setLayout(new BorderLayout(DesignTokens.SPACE_3, DesignTokens.SPACE_3));

        // Top actions: checkboxes for what to include + create button
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, DesignTokens.SPACE_2, 0));
        topPanel.setOpaque(false);

        chkConfig = new JCheckBox("Config", true);
        topPanel.add(chkConfig);

        chkVault = new JCheckBox("Vault", true);
        topPanel.add(chkVault);

        chkWorkflows = new JCheckBox("Workflows", true);
        topPanel.add(chkWorkflows);

        chkHistory = new JCheckBox("History", true);
        topPanel.add(chkHistory);

        btnCreate = new JButton("Create Backup", SvgIconFactory.get(AppIcon.ARCHIVE, 14));
        btnCreate.addActionListener(e -> triggerCreateBackup());
        StandardDialog.styleDialogButton(btnCreate);
        topPanel.add(btnCreate);

        add(createStackedHeader("Backup & Restore application data", topPanel), BorderLayout.NORTH);

        // Table of existing backups
        String[] cols = {"Date / Time", "Size", "Config", "Vault", "Workflows", "History", "Backup ID"};
        tableModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        table = new JTable(tableModel);
        table.setRowHeight(DesignTokens.TABLE_ROW);
        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(BorderFactory.createEmptyBorder(6, 16, 6, 16));

        // Action buttons for selected backup. Created before the selection
        // listener below references them, so the final fields are definitely
        // assigned when the lambda captures them.
        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, DesignTokens.SPACE_2, 0));
        actionPanel.setOpaque(false);

        btnRestore = new JButton("Restore Selected", SvgIconFactory.get(AppIcon.REFRESH, 14));
        btnRestore.setEnabled(false);
        btnRestore.addActionListener(e -> triggerRestore());
        StandardDialog.styleDialogButton(btnRestore);
        actionPanel.add(btnRestore);

        btnDelete = new JButton("Delete", SvgIconFactory.get(AppIcon.DELETE, 14));
        btnDelete.setEnabled(false);
        btnDelete.addActionListener(e -> triggerDelete());
        StandardDialog.styleDialogButton(btnDelete);
        actionPanel.add(btnDelete);

        table.getSelectionModel().addListSelectionListener(e -> {
            boolean hasSel = table.getSelectedRow() >= 0;
            btnRestore.setEnabled(hasSel);
            btnDelete.setEnabled(hasSel);
        });

        // Log area
        logArea = new JTextArea(8, 20);
        logArea.setEditable(false);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        logArea.setText("Select a backup and click 'Restore Selected' to restore application data.\n" +
                        "Click 'Create Backup' to create a new backup with the selected options.\n");
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(BorderFactory.createTitledBorder("Backup & Restore Console"));

        // Split pane: table on top, actions + log on bottom
        JPanel bottomPanel = new JPanel(new BorderLayout(DesignTokens.SPACE_2, DesignTokens.SPACE_2));
        bottomPanel.setOpaque(false);
        bottomPanel.add(actionPanel, BorderLayout.NORTH);
        bottomPanel.add(logScroll, BorderLayout.CENTER);

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, bottomPanel);
        splitPane.setDividerLocation(300);
        splitPane.setBorder(BorderFactory.createEmptyBorder(0, DesignTokens.SPACE_5, DesignTokens.SPACE_3, DesignTokens.SPACE_5));
        add(splitPane, BorderLayout.CENTER);

        JButton btnClose = new JButton("Close");
        btnClose.addActionListener(e -> dispose());
        add(createButtonBar(btnClose), BorderLayout.SOUTH);

        refreshTable();
        finish(950, 620);
    }

    private void refreshTable() {
        tableModel.setRowCount(0);
        if (backupService == null) return;
        Thread.ofVirtual().name("backup-list").start(() -> {
            List<BackupInfo> list = backupService.listBackups();
            SwingUtilities.invokeLater(() -> {
                this.backups = list;
                for (BackupInfo b : list) {
                    tableModel.addRow(new Object[]{
                            TIME_FORMAT.format(Instant.ofEpochMilli(b.timestamp())),
                            formatSize(b.sizeBytes()),
                            b.includesConfig() ? "✅" : "❌",
                            b.includesVault() ? "✅" : "❌",
                            b.includesWorkflows() ? "✅" : "❌",
                            b.includesPromptHistory() ? "✅" : "❌",
                            b.id()
                    });
                }
                table.repaint();
            });
        });
    }

    private void triggerCreateBackup() {
        boolean includeConfig = chkConfig.isSelected();
        boolean includeVault = chkVault.isSelected();
        boolean includeWorkflows = chkWorkflows.isSelected();
        boolean includeHistory = chkHistory.isSelected();

        if (!includeConfig && !includeVault && !includeWorkflows && !includeHistory) {
            JOptionPane.showMessageDialog(this,
                    "Please select at least one component to backup.",
                    "No Selection",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        logArea.append("\n[" + TIME_FORMAT.format(Instant.now()) + "] Creating backup...\n");
        btnCreate.setEnabled(false);

        Thread.ofVirtual().name("backup-create").start(() -> {
            try {
                BackupInfo info = backupService.createBackup(includeConfig, includeVault, includeWorkflows, includeHistory);
                SwingUtilities.invokeLater(() -> {
                    logArea.append("✅ Backup created: " + info.filename() + " (" + formatSize(info.sizeBytes()) + ")\n");
                    btnCreate.setEnabled(true);
                    refreshTable();
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    logArea.append("❌ Backup failed: " + ex.getMessage() + "\n");
                    btnCreate.setEnabled(true);
                });
            }
        });
    }

    private void triggerRestore() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this,
                    "Please select a backup to restore.",
                    "No Selection",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        BackupInfo selected = backups.get(selectedRow);
        
        int confirm = JOptionPane.showConfirmDialog(this,
                "Restore from backup:\n" + selected.filename() + "\n\n" +
                "This will overwrite current data. Continue?",
                "Confirm Restore",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);

        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        logArea.append("\n[" + TIME_FORMAT.format(Instant.now()) + "] Restoring from " + selected.filename() + "...\n");
        btnRestore.setEnabled(false);

        Thread.ofVirtual().name("backup-restore").start(() -> {
            try {
                backupService.restoreBackup(
                        selected.id(),
                        selected.includesConfig(),
                        selected.includesVault(),
                        selected.includesWorkflows(),
                        selected.includesPromptHistory()
                );
                SwingUtilities.invokeLater(() -> {
                    logArea.append("✅ Restore completed successfully.\n");
                    logArea.append("⚠️  Please restart the application for changes to take effect.\n");
                    btnRestore.setEnabled(true);
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    logArea.append("❌ Restore failed: " + ex.getMessage() + "\n");
                    btnRestore.setEnabled(true);
                });
            }
        });
    }

    private void triggerDelete() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow < 0) {
            return;
        }

        BackupInfo selected = backups.get(selectedRow);

        int confirm = JOptionPane.showConfirmDialog(this,
                "Delete backup:\n" + selected.filename() + "?",
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);

        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        logArea.append("\n[" + TIME_FORMAT.format(Instant.now()) + "] Deleting " + selected.filename() + "...\n");

        Thread.ofVirtual().name("backup-delete").start(() -> {
            try {
                backupService.deleteBackup(selected.id());
                SwingUtilities.invokeLater(() -> {
                    logArea.append("✅ Backup deleted.\n");
                    refreshTable();
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    logArea.append("❌ Delete failed: " + ex.getMessage() + "\n");
                });
            }
        });
    }

    private String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
        return String.format("%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }
}