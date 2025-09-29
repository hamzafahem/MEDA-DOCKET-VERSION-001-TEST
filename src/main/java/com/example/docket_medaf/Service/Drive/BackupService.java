package com.example.docket_medaf.Service.Drive;

import com.example.docket_medaf.Entity.Document;
import com.example.docket_medaf.Entity.Docket;
import com.example.docket_medaf.Repository.DocumentRepository;
import com.example.docket_medaf.Repository.DocketRepository;
import com.example.docket_medaf.Service.Drive.GoogleDriveService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.FileInputStream;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class BackupService {

    @Value("${medaf.storage.basePath}")
    private String basePath;

    private final GoogleDriveService driveService;
    private final DocumentRepository documentRepo;
    private final DocketRepository docketRepo;

    private static final Pattern PATH_PATTERN = Pattern
            .compile(".*[/\\\\]dockets[/\\\\]dockets[/\\\\]([0-9]{3}-[0-9]{8})[/\\\\](LTA|POD)[/\\\\]([^/\\\\]+)$");

    public BackupService(GoogleDriveService driveService,
            DocumentRepository documentRepo,
            DocketRepository docketRepo) {
        this.driveService = driveService;
        this.documentRepo = documentRepo;
        this.docketRepo = docketRepo;
    }

    @Transactional
    public int runOnce() throws Exception {
        System.out.println("=== BACKUP SERVICE DEBUG START ===");
        System.out.println("Base Path: " + basePath);

        Path root = Path.of(basePath);
        System.out.println("Root Path Exists: " + Files.exists(root));
        System.out.println("Root Path Is Directory: " + Files.isDirectory(root));

        if (!Files.exists(root)) {
            System.out.println("ERROR: Base path does not exist: " + basePath);
            return 0;
        }

        int uploaded = 0;
        int totalFilesFound = 0;
        int patternMatches = 0;
        int alreadyUploaded = 0;

        System.out.println("Walking directory tree...");

        try (var stream = Files.walk(root, 6)) {
            for (Path p : (Iterable<Path>) stream.filter(Files::isRegularFile)::iterator) {
                try {
                    totalFilesFound++;
                    String path = p.toString();
                    System.out.println("Found file [" + totalFilesFound + "]: " + path);

                    Matcher m = PATH_PATTERN.matcher(path);
                    if (!m.matches()) {
                        System.out.println("  ❌ Does NOT match pattern");
                        continue;
                    }

                    patternMatches++;
                    System.out.println("  ✅ Matches pattern! (#" + patternMatches + ")");

                    String docketNumber = m.group(1);
                    String docType = m.group(2);
                    String fileName = m.group(3);

                    System.out.println("  Extracted:");
                    System.out.println("    Docket Number: " + docketNumber);
                    System.out.println("    Document Type: " + docType);
                    System.out.println("    File Name: " + fileName);

                    // Validation
                    if (docketNumber == null || docketNumber.trim().isEmpty() ||
                            docType == null || docType.trim().isEmpty() ||
                            fileName == null || fileName.trim().isEmpty()) {
                        System.out.println("  ❌ Invalid extracted values");
                        continue;
                    }

                    // Calculate SHA-256
                    System.out.println("  🔄 Calculating SHA-256...");
                    String sha256 = sha256Of(p);
                    long size = Files.size(p);
                    Instant lm = Files.getLastModifiedTime(p).toInstant();
                    System.out.println("  SHA-256: " + sha256 + " (size: " + size + " bytes)");

                    // Check if THIS EXACT FILE PATH already exists
                    var existingByPath = documentRepo.findByFilePath(path);
                    if (existingByPath.isPresent()) {
                        System.out.println("  ✅ Exact file path already exists in DB");
                        continue;
                    }

                    // Check if same content exists - use findAll to avoid the multiple results
                    // error
                    var allDocuments = documentRepo.findAll();
                    var existingBySha = allDocuments.stream()
                            .filter(doc -> sha256.equals(doc.getSha256()))
                            .findFirst();

                    if (existingBySha.isPresent()) {
                        System.out.println("  🔄 Same content exists but different path - creating reference");

                        // Create folder structure even for duplicates
                        String rootId = driveService.getRootFolderIdOrThrow();
                        String docketFolderId = driveService.getOrCreateFolder(rootId, docketNumber);
                        String typeFolderId = driveService.getOrCreateFolder(docketFolderId, docType);

                        // Get existing Drive file info
                        Document existingDoc = existingBySha.get();

                        // Create database entry that references the same Drive file
                        Document newDoc = new Document();
                        newDoc.setFileName(fileName);
                        newDoc.setFilePath(path);
                        newDoc.setType(docType);
                        newDoc.setUploadedAt(Instant.now());
                        newDoc.setDriveFileId(existingDoc.getDriveFileId()); // Same Drive file
                        newDoc.setWebViewLink(existingDoc.getWebViewLink()); // Same link
                        newDoc.setSha256(sha256);
                        newDoc.setSizeBytes(size);
                        newDoc.setLocalModifiedAt(lm);

                        // Link to docket if exists
                        Docket docket = docketRepo.findByDocketNumber(docketNumber).orElse(null);
                        newDoc.setDocket(docket);

                        documentRepo.save(newDoc);
                        System.out.println("  ✅ Created reference entry for duplicate content");
                        alreadyUploaded++;
                        continue;
                    }

                    System.out.println("  📤 New file - starting upload process...");

                    // Find docket
                    Docket docket = docketRepo.findByDocketNumber(docketNumber).orElse(null);
                    System.out.println("  Docket found in DB: " + (docket != null ? "Yes" : "No"));

                    // Create folder structure
                    System.out.println("  📁 Creating folder structure...");
                    String rootId = driveService.getRootFolderIdOrThrow();
                    System.out.println("    Root folder ID: " + rootId);

                    String docketFolderId = driveService.getOrCreateFolder(rootId, docketNumber);
                    System.out.println("    Docket folder ID: " + docketFolderId);

                    String typeFolderId = driveService.getOrCreateFolder(docketFolderId, docType);
                    System.out.println("    Type folder ID: " + typeFolderId);

                    // Upload to Drive
                    System.out.println("  ☁️ Uploading to Google Drive...");
                    var driveFile = driveService.upload(p.toFile(), typeFolderId);
                    System.out.println("  ✅ Upload successful! Drive ID: " + driveFile.getId());

                    // Save to database
                    System.out.println("  💾 Saving to database...");
                    Document doc = new Document();
                    doc.setFileName(fileName);
                    doc.setFilePath(path);
                    doc.setType(docType);
                    doc.setUploadedAt(Instant.now());
                    doc.setDriveFileId(driveFile.getId());
                    doc.setWebViewLink(driveFile.getWebViewLink());
                    doc.setSha256(sha256);
                    doc.setSizeBytes(size);
                    doc.setLocalModifiedAt(lm);
                    doc.setDocket(docket);

                    documentRepo.save(doc);
                    uploaded++;
                    System.out.println("  ✅ Successfully backed up file #" + uploaded);

                } catch (Exception e) {
                    System.err.println("  ❌ Error processing file " + p + ": " + e.getMessage());
                    e.printStackTrace();
                }
            }
        }

        System.out.println("=== BACKUP SUMMARY ===");
        System.out.println("Total files found: " + totalFilesFound);
        System.out.println("Files matching pattern: " + patternMatches);
        System.out.println("Already uploaded (skipped): " + alreadyUploaded);
        System.out.println("Newly uploaded: " + uploaded);
        System.out.println("=== BACKUP SERVICE DEBUG END ===");

        return uploaded;
    }

    private static String sha256Of(Path p) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (var in = new FileInputStream(p.toFile())) {
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) != -1)
                md.update(buf, 0, r);
        }
        return HexFormat.of().formatHex(md.digest());
    }
}