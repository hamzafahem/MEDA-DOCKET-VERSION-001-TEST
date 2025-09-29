package com.example.docket_medaf.Controller.driveContro;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import com.example.docket_medaf.Service.Drive.BackupService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import com.example.docket_medaf.Service.Drive.BackupService;
import com.example.docket_medaf.Service.Drive.GoogleDriveService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/backup")
public class BackupController {

    private final BackupService backupService;
    private final GoogleDriveService driveService;

    @Value("${medaf.storage.basePath}")
    private String basePath;

    private static final Pattern PATH_PATTERN = Pattern
            .compile(".*[/\\\\]dockets[/\\\\]dockets[/\\\\]([0-9]{3}-[0-9]{8})[/\\\\](LTA|POD)[/\\\\]([^/\\\\]+)$");

    public BackupController(BackupService backupService, GoogleDriveService driveService) {
        this.backupService = backupService;
        this.driveService = driveService;
    }

    @PostMapping("/run")
    public String run() throws Exception {
        int n = backupService.runOnce();
        return "Backed up " + n + " files.";
    }

    @PostMapping("/force-folders")
    public Map<String, Object> forceFolderCreation() {
        Map<String, Object> result = new HashMap<>();
        int foldersCreated = 0;

        try {
            Path root = Path.of(basePath);
            if (!Files.exists(root)) {
                result.put("status", "error");
                result.put("message", "Base path does not exist: " + basePath);
                return result;
            }

            // Get root Drive folder
            String rootFolderId = driveService.getRootFolderIdOrThrow();
            System.out.println("Force folder creation - Root ID: " + rootFolderId);

            // Track unique docket/type combinations
            Map<String, String> uniqueCombinations = new HashMap<>();

            try (var stream = Files.walk(root, 6)) {
                var files = stream.filter(Files::isRegularFile)
                        .map(Path::toString)
                        .collect(Collectors.toList());

                for (String filePath : files) {
                    Matcher m = PATH_PATTERN.matcher(filePath);
                    if (m.matches()) {
                        String docketNumber = m.group(1);
                        String docType = m.group(2);
                        String key = docketNumber + "/" + docType;

                        if (!uniqueCombinations.containsKey(key)) {
                            uniqueCombinations.put(key, filePath);
                            System.out.println("Found combination: " + key + " in " + filePath);
                        }
                    }
                }
            }

            // Force create all folder combinations
            for (String combination : uniqueCombinations.keySet()) {
                String[] parts = combination.split("/");
                String docketNumber = parts[0];
                String docType = parts[1];

                try {
                    System.out.println("Force creating: " + combination);
                    String docketFolderId = driveService.getOrCreateFolder(rootFolderId, docketNumber);
                    String typeFolderId = driveService.getOrCreateFolder(docketFolderId, docType);
                    System.out.println("Created/Found: " + docketNumber + "/" + docType + " -> " + typeFolderId);
                    foldersCreated++;
                } catch (Exception e) {
                    System.err.println("Error creating folder " + combination + ": " + e.getMessage());
                }
            }

            result.put("status", "success");
            result.put("foldersProcessed", foldersCreated);
            result.put("uniqueCombinations", uniqueCombinations.keySet());

        } catch (Exception e) {
            result.put("status", "error");
            result.put("error", e.getMessage());
            e.printStackTrace();
        }

        return result;
    }

    @GetMapping("/diagnose")
    public Map<String, Object> diagnose() {
        Map<String, Object> result = new HashMap<>();

        try {
            Path root = Path.of(basePath);
            result.put("basePath", basePath);
            result.put("pathExists", Files.exists(root));
            result.put("isDirectory", Files.isDirectory(root));

            if (Files.exists(root)) {
                // List immediate contents
                var contents = Files.list(root)
                        .limit(20)
                        .map(path -> {
                            Map<String, Object> item = new HashMap<>();
                            item.put("name", path.getFileName().toString());
                            item.put("isDirectory", Files.isDirectory(path));
                            item.put("fullPath", path.toString());
                            return item;
                        })
                        .collect(Collectors.toList());
                result.put("contents", contents);

                // Count total files recursively
                try (var stream = Files.walk(root, 6)) {
                    long fileCount = stream.filter(Files::isRegularFile).count();
                    result.put("totalFilesFound", fileCount);

                    // Show first few file paths for pattern analysis
                    var sampleFiles = Files.walk(root, 6)
                            .filter(Files::isRegularFile)
                            .limit(10)
                            .map(Path::toString)
                            .collect(Collectors.toList());
                    result.put("sampleFiles", sampleFiles);

                    // Analyze docket/type combinations
                    Map<String, Integer> combinations = new HashMap<>();
                    Files.walk(root, 6)
                            .filter(Files::isRegularFile)
                            .map(Path::toString)
                            .forEach(filePath -> {
                                Matcher m = PATH_PATTERN.matcher(filePath);
                                if (m.matches()) {
                                    String combination = m.group(1) + "/" + m.group(2);
                                    combinations.put(combination, combinations.getOrDefault(combination, 0) + 1);
                                }
                            });
                    result.put("docketTypeCombinations", combinations);
                }
            }

            result.put("status", "success");
        } catch (Exception e) {
            result.put("status", "error");
            result.put("error", e.getMessage());
            e.printStackTrace();
        }

        return result;
    }
}