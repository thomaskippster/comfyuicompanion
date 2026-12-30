package de.tki.comfyuicompanion.ui;
import org.json.JSONObject;
import org.json.JSONArray;

import de.tki.comfyuicompanion.service.IModelValidator;
import de.tki.comfyuicompanion.service.impl.ConfigService;
import de.tki.comfyuicompanion.service.impl.ModelHashRegistry;
import de.tki.comfyuicompanion.ui.icons.AppIcon;
import de.tki.comfyuicompanion.ui.icons.SvgIconFactory;
import de.tki.comfyuicompanion.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Dialog for deduplicating models.
 */
public class DeduplicationDialog extends StandardDialog {
    private final ConfigService configService;
    private final IModelValidator modelValidator;
    private final ModelHashRegistry hashRegistry;
    
    private final JTextArea logArea;
    private final JButton scanBtn;
    private final JButton deduplicateBtn;
    private final Map<String, List<Path>> duplicateGroups = new HashMap<>();
    
    /**
     * Constructs a new DeduplicationDialog.
     * @param owner the owner frame
     * @param configService configuration service
     * @param modelValidator validator service
     * @param hashRegistry hash registry
     */
    public DeduplicationDialog(Frame owner, ConfigService configService, IModelValidator modelValidator, ModelHashRegistry hashRegistry) {
        super(owner, "Storage Optimizer");
        this.configService = configService;
        this.modelValidator = modelValidator;
        this.hashRegistry = hashRegistry;

        setLayout(new BorderLayout(DesignTokens.SPACE_3, DesignTokens.SPACE_3));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, DesignTokens.SPACE_2, 0));
        actions.setOpaque(false);
        scanBtn = new JButton("Scan for Duplicates", SvgIconFactory.get(AppIcon.SEARCH));
        deduplicateBtn = new JButton("Safe Delete & Hardlink", SvgIconFactory.get(AppIcon.LINK));
        deduplicateBtn.setEnabled(false);
        StandardDialog.styleDialogButton(scanBtn);
        StandardDialog.styleDialogButton(deduplicateBtn);
        actions.add(scanBtn);
        actions.add(deduplicateBtn);
        add(createStackedHeader("Find duplicate models and reclaim disk space", actions), BorderLayout.NORTH);

        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        Color bg = UIManager.getColor("TextArea.background");
        Color fg = UIManager.getColor("TextArea.foreground");
        if (bg != null) logArea.setBackground(bg);
        if (fg != null) logArea.setForeground(fg);
        logArea.setMargin(new Insets(10, 10, 10, 10));
        add(new JScrollPane(logArea), BorderLayout.CENTER);

        logArea.setText("Press 'Scan for Duplicates' to scan the models directory.\n" +
                "This will:\n" +
                " 1. Group files by exact byte size.\n" +
                " 2. Calculate fast hashes for matching sizes.\n" +
                " 3. Compute full SHA-256 for identical fast hashes to ensure absolute safety.\n" +
                " 4. Replace duplicates with NTFS hardlinks to reclaim SSD space.");

        scanBtn.addActionListener(e -> startScan());
        deduplicateBtn.addActionListener(e -> runDeduplication());
        finish(800, 520);
    }

    private void startScan() {
        scanBtn.setEnabled(false);
        deduplicateBtn.setEnabled(false);
        duplicateGroups.clear();
        logArea.setText("🔍 Scanning models directory...\n");

        String baseDir = configService.getModelsPath();
        if (baseDir == null || baseDir.isEmpty()) {
            logArea.append("❌ Models directory is not configured in Settings.\n");
            scanBtn.setEnabled(true);
            return;
        }

        File root = new File(baseDir);
        if (!root.exists() || !root.isDirectory()) {
            logArea.append("❌ Models directory does not exist: " + baseDir + "\n");
            scanBtn.setEnabled(true);
            return;
        }

        Thread.ofVirtual().name("deduplication-scan").start(() -> {
            boolean wasFastHashEnabled = configService.isFastHashEnabled();
            try {
                // 1. Walk files
                List<Path> files;
                try (Stream<Path> stream = Files.walk(root.toPath())) {
                    files = stream
                            .filter(Files::isRegularFile)
                            .filter(p -> {
                                String name = p.getFileName().toString().toLowerCase();
                                return name.endsWith(".safetensors") || name.endsWith(".ckpt") || name.endsWith(".sft") || name.endsWith(".pth") || name.endsWith(".pt") || name.endsWith(".bin");
                            })
                            .collect(Collectors.toList());
                }

                updateLog("Found " + files.size() + " model files. Grouping by size...");

                // 2. Group by size
                Map<Long, List<Path>> sizeGroups = new HashMap<>();
                for (Path p : files) {
                    long size = Files.size(p);
                    sizeGroups.computeIfAbsent(size, k -> new ArrayList<>()).add(p);
                }

                // Filter sizes with > 1 files
                List<List<Path>> candidates = sizeGroups.entrySet().stream()
                        .filter(e -> e.getValue().size() > 1)
                        .map(Map.Entry::getValue)
                        .collect(Collectors.toList());

                if (candidates.isEmpty()) {
                    updateLog("✅ No duplicate sizes found. Library is fully optimized!");
                    return;
                }

                updateLog("Found " + candidates.size() + " size-matching groups. Computing hashes...");

                // Enable fast hash temporarily for scanning
                configService.setFastHashEnabled(true);
                
                int checked = 0;
                long totalCandidates = candidates.stream().mapToInt(List::size).sum();

                // Group by hash
                Map<String, List<Path>> tempHashGroups = new HashMap<>();

                for (List<Path> pathList : candidates) {
                    for (Path p : pathList) {
                        checked++;
                        final int cur = checked;
                        SwingUtilities.invokeLater(() -> logArea.append("Hashing (" + cur + "/" + totalCandidates + "): " + p.getFileName() + "\n"));

                        String hash = modelValidator.calculateHash(p.toFile());
                        if (hash != null) {
                            tempHashGroups.computeIfAbsent(hash, k -> new ArrayList<>()).add(p);
                        }
                    }
                }

                // Filter exact duplicates by verifying with full SHA-256
                Map<String, List<Path>> exactDuplicates = new HashMap<>();
                for (Map.Entry<String, List<Path>> entry : tempHashGroups.entrySet()) {
                    if (entry.getValue().size() > 1) {
                        Map<String, List<Path>> fullHashGroups = new HashMap<>();
                        for (Path p : entry.getValue()) {
                            SwingUtilities.invokeLater(() -> logArea.append("Verifying full SHA-256: " + p.getFileName() + "\n"));
                            String fullHash = modelValidator.calculateFullSha256(p.toFile());
                            if (fullHash != null) {
                                fullHashGroups.computeIfAbsent(fullHash, k -> new ArrayList<>()).add(p);
                            }
                        }
                        for (Map.Entry<String, List<Path>> fullEntry : fullHashGroups.entrySet()) {
                            if (fullEntry.getValue().size() > 1) {
                                ((JSONObject) exactDuplicates).put(fullEntry.getKey(), fullEntry.getValue());
                            }
                        }
                    }
                }

                if (exactDuplicates.isEmpty()) {
                    updateLog("✅ No exact duplicates found after hash checks.");
                } else {
                    duplicateGroups.putAll(exactDuplicates);
                    StringBuilder sb = new StringBuilder("\n👯 Found duplicates:\n\n");
                    long totalSavings = 0;

                    for (Map.Entry<String, List<Path>> entry : exactDuplicates.entrySet()) {
                        sb.append("SHA-256: ").append(entry.getKey().substring(0, 10)).append("...\n");
                        long size = Files.size(entry.getValue().get(0));
                        totalSavings += size * (entry.getValue().size() - 1);
                        
                        for (int i = 0; i < entry.getValue().size(); i++) {
                            Path p = entry.getValue().get(i);
                            sb.append(i == 0 ? "  [KEEP] " : "  [DUP]  ").append(p.toAbsolutePath()).append("\n");
                        }
                        sb.append("\n");
                    }
                    sb.append(String.format("Potential savings: %.2f GB\n", totalSavings / (1024.0 * 1024.0 * 1024.0)));
                    sb.append("Press 'Safe Delete & Hardlink' to optimize these files.");
                    updateLog(sb.toString());
                    SwingUtilities.invokeLater(() -> deduplicateBtn.setEnabled(true));
                }

            } catch (java.io.IOException | RuntimeException ex) {
                updateLog("❌ Error: " + ex.getMessage());
            } finally {
                configService.setFastHashEnabled(wasFastHashEnabled);
                SwingUtilities.invokeLater(() -> scanBtn.setEnabled(true));
            }
        });
    }

    private void runDeduplication() {
        int confirm = JOptionPane.showConfirmDialog(this,
                "This will delete all duplicate copies and replace them with NTFS hardlinks to the kept file.\n" +
                "This keeps the file visible in all folders, but stores it only ONCE on disk.\n\n" +
                "Do you want to proceed?", "Confirm Deduplication", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        
        if (confirm != JOptionPane.YES_OPTION) return;

        scanBtn.setEnabled(false);
        deduplicateBtn.setEnabled(false);
        logArea.setText("⚙️ Optimizing files...\n");

        Thread.ofVirtual().name("deduplication-action").start(() -> {
            long totalSaved = 0;
            int count = 0;
            try {
                for (Map.Entry<String, List<Path>> entry : duplicateGroups.entrySet()) {
                    List<Path> paths = entry.getValue();
                    Path keptFile = paths.get(0);
                    long size = Files.size(keptFile);

                    for (int i = 1; i < paths.size(); i++) {
                        Path dupFile = paths.get(i);
                        updateLog("Optimizing duplicate: " + dupFile.getFileName());

                        // Delete duplicate
                        Files.delete(dupFile);

                        // Create hardlink
                        Files.createLink(dupFile, keptFile);

                        // Unregister from hash cache so it updates
                        hashRegistry.unregister(dupFile.toFile());

                        totalSaved += size;
                        count++;
                    }
                }
                updateLog(String.format("\n✅ Success! Deduplicated %d files.\nSaved %.2f GB of SSD storage!", count, totalSaved / (1024.0 * 1024.0 * 1024.0)));
            } catch (java.io.IOException | RuntimeException ex) {
                updateLog("❌ Error during deduplication: " + ex.getMessage());
            } finally {
                SwingUtilities.invokeLater(() -> scanBtn.setEnabled(true));
            }
        });
    }

    private void updateLog(String msg) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(msg + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }
}
