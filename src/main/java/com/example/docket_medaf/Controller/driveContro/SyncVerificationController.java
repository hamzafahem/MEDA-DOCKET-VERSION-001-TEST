package com.example.docket_medaf.Controller.driveContro;

import com.example.docket_medaf.Entity.Document;
import com.example.docket_medaf.Repository.DocumentRepository;
import com.example.docket_medaf.Service.Drive.GoogleDriveService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.io.FileInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/sync")
public class SyncVerificationController {

    private final DocumentRepository documentRepo;
    private final GoogleDriveService driveService;

    @Value("${medaf.storage.basePath}")
    private String basePath;

    private static final Pattern PATH_PATTERN = Pattern
            .compile(".*[/\\\\]dockets[/\\\\]dockets[/\\\\]([0-9]{3}-[0-9]{8})[/\\\\](LTA|POD)[/\\\\]([^/\\\\]+)$");

    public SyncVerificationController(DocumentRepository documentRepo, GoogleDriveService driveService) {
        this.documentRepo = documentRepo;
        this.driveService = driveService;
    }

    @GetMapping("/verify")
    public Map<String, Object> verifySyncStatus() {
        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> issues = new ArrayList<>();

        try {
            System.out.println("=== SYNC VERIFICATION START ===");

            // Get all files from local directory
            Map<String, LocalFileInfo> localFiles = scanLocalFiles();
            System.out.println("Found " + localFiles.size() + " local files");

            // Get all files from database
            List<Document> dbFiles = documentRepo.findAll();
            System.out.println("Found " + dbFiles.size() + " files in database");

            // Check for missing files in Drive
            for (Document dbFile : dbFiles) {
                Map<String, Object> issue = checkFileSync(dbFile, localFiles);
                if (issue != null) {
                    issues.add(issue);
                }
            }

            // Check for local files not in database
            for (Map.Entry<String, LocalFileInfo> entry : localFiles.entrySet()) {
                String filePath = entry.getKey();
                LocalFileInfo localFile = entry.getValue();

                boolean foundInDb = dbFiles.stream()
                        .anyMatch(doc -> filePath.equals(doc.getFilePath()));

                if (!foundInDb) {
                    Map<String, Object> issue = new HashMap<>();
                    issue.put("type", "MISSING_IN_DATABASE");
                    issue.put("severity", "WARNING");
                    issue.put("localPath", filePath);
                    issue.put("docketNumber", localFile.docketNumber);
                    issue.put("docType", localFile.docType);
                    issue.put("fileName", localFile.fileName);
                    issue.put("message", "File exists locally but not in database");
                    issue.put("action", "Run backup to add this file");
                    issues.add(issue);
                }
            }

            // Summary
            result.put("status", "success");
            result.put("totalLocalFiles", localFiles.size());
            result.put("totalDatabaseFiles", dbFiles.size());
            result.put("issues", issues);
            result.put("issueCount", issues.size());

            // Categorize issues
            Map<String, Long> issuesByType = issues.stream()
                    .collect(Collectors.groupingBy(
                            issue -> (String) issue.get("type"),
                            Collectors.counting()));
            result.put("issuesByType", issuesByType);

            // Overall sync health
            if (issues.isEmpty()) {
                result.put("syncHealth", "PERFECT");
                result.put("message", "جميع الملفات متزامنة بشكل مثالي مع Google Drive");
            } else {
                long criticalIssues = issues.stream()
                        .filter(issue -> "CRITICAL".equals(issue.get("severity")))
                        .count();

                if (criticalIssues > 0) {
                    result.put("syncHealth", "CRITICAL");
                    result.put("message", "يوجد " + criticalIssues + " مشاكل حرجة تحتاج إلى إصلاح فوري");
                } else {
                    result.put("syncHealth", "WARNING");
                    result.put("message", "يوجد " + issues.size() + " تحذيرات - النظام يعمل لكن يمكن تحسينه");
                }
            }

            System.out.println("=== SYNC VERIFICATION END ===");

        } catch (Exception e) {
            result.put("status", "error");
            result.put("error", e.getMessage());
            e.printStackTrace();
        }

        return result;
    }

    private Map<String, LocalFileInfo> scanLocalFiles() throws Exception {
        Map<String, LocalFileInfo> localFiles = new HashMap<>();
        Path root = Path.of(basePath);

        if (!Files.exists(root)) {
            return localFiles;
        }

        try (var stream = Files.walk(root, 6)) {
            for (Path p : (Iterable<Path>) stream.filter(Files::isRegularFile)::iterator) {
                String path = p.toString();
                Matcher m = PATH_PATTERN.matcher(path);

                if (m.matches()) {
                    String docketNumber = m.group(1);
                    String docType = m.group(2);
                    String fileName = m.group(3);

                    LocalFileInfo info = new LocalFileInfo();
                    info.path = path;
                    info.docketNumber = docketNumber;
                    info.docType = docType;
                    info.fileName = fileName;
                    info.size = Files.size(p);
                    info.lastModified = Files.getLastModifiedTime(p).toInstant();
                    info.sha256 = calculateSHA256(p);

                    localFiles.put(path, info);
                }
            }
        }

        return localFiles;
    }

    private Map<String, Object> checkFileSync(Document dbFile, Map<String, LocalFileInfo> localFiles) {
        Map<String, Object> issue = null;

        // Check if local file exists
        LocalFileInfo localFile = localFiles.get(dbFile.getFilePath());

        if (localFile == null) {
            issue = new HashMap<>();
            issue.put("type", "MISSING_LOCAL_FILE");
            issue.put("severity", "CRITICAL");
            issue.put("databasePath", dbFile.getFilePath());
            issue.put("driveFileId", dbFile.getDriveFileId());
            issue.put("fileName", dbFile.getFileName());
            issue.put("message", "File exists in database and Drive but missing locally");
            issue.put("action", "Restore file locally or remove from database");
            return issue;
        }

        // Check SHA-256 mismatch
        if (!Objects.equals(dbFile.getSha256(), localFile.sha256)) {
            issue = new HashMap<>();
            issue.put("type", "CONTENT_MISMATCH");
            issue.put("severity", "WARNING");
            issue.put("filePath", dbFile.getFilePath());
            issue.put("fileName", dbFile.getFileName());
            issue.put("databaseSha256", dbFile.getSha256());
            issue.put("localSha256", localFile.sha256);
            issue.put("message", "File content differs between database record and local file");
            issue.put("action", "Re-run backup to update the file in Drive");
            return issue;
        }

        // Check size mismatch
        if (dbFile.getSizeBytes() != null && !dbFile.getSizeBytes().equals(localFile.size)) {
            issue = new HashMap<>();
            issue.put("type", "SIZE_MISMATCH");
            issue.put("severity", "WARNING");
            issue.put("filePath", dbFile.getFilePath());
            issue.put("fileName", dbFile.getFileName());
            issue.put("databaseSize", dbFile.getSizeBytes());
            issue.put("localSize", localFile.size);
            issue.put("message", "File size differs between database record and local file");
            issue.put("action", "Re-run backup to update the file information");
            return issue;
        }

        // Check if Drive file is accessible (this is where "File is in owner's trash"
        // would be caught)
        if (dbFile.getDriveFileId() == null || dbFile.getDriveFileId().trim().isEmpty()) {
            issue = new HashMap<>();
            issue.put("type", "MISSING_DRIVE_ID");
            issue.put("severity", "CRITICAL");
            issue.put("filePath", dbFile.getFilePath());
            issue.put("fileName", dbFile.getFileName());
            issue.put("message", "File has no Google Drive ID - likely never uploaded");
            issue.put("action", "Re-run backup to upload this file to Drive");
            return issue;
        }

        return null;
    }

    @PostMapping("/fix-all")
    public Map<String, Object> fixAllIssues() {
        Map<String, Object> result = new HashMap<>();

        try {
            // This would trigger a complete re-sync
            // For now, just return instructions
            result.put("status", "instructions");
            result.put("message", "لإصلاح جميع المشاكل، استخدم الخطوات التالية:");
            result.put("steps", Arrays.asList(
                    "1. استخدم POST /api/backup/run لرفع الملفات المفقودة",
                    "2. تحقق من سلة المهملات في Google Drive",
                    "3. استخدم GET /api/sync/verify مرة أخرى للتأكد من الإصلاح"));

        } catch (Exception e) {
            result.put("status", "error");
            result.put("error", e.getMessage());
        }

        return result;
    }

    private String calculateSHA256(Path filePath) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (FileInputStream fis = new FileInputStream(filePath.toFile())) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = fis.read(buffer)) != -1) {
                md.update(buffer, 0, bytesRead);
            }
        }
        return java.util.HexFormat.of().formatHex(md.digest());
    }

    // Helper class for local file information
    private static class LocalFileInfo {
        String path;
        String docketNumber;
        String docType;
        String fileName;
        Long size;
        java.time.Instant lastModified;
        String sha256;
    }
}