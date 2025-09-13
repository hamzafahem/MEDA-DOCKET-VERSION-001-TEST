package com.example.docket_medaf.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import lombok.extern.slf4j.Slf4j;

/**
 * Service pour gérer le stockage des documents LTA/POD
 * Structure: /storage/dockets/{docketNumber}/{type}/filename
 */
@Service
@Slf4j
public class DocumentStorageService {
    @Value("${medaf.storage.basePath:/var/medaf/storage}")
    private String basePath;

    private static final DateTimeFormatter FILE_TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    /**
     * Stocke un document dans le dossier approprié
     */
    public StoredDocument storeDocument(String docketNumber, String documentType, MultipartFile file)
            throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("Le fichier est vide");
        }

        Path typeDirectory = getTypeDirectory(docketNumber, documentType);
        Files.createDirectories(typeDirectory);

        String timestamp = LocalDateTime.now().format(FILE_TIMESTAMP);
        String originalFilename = file.getOriginalFilename();
        String cleanFilename = cleanFilename(originalFilename);
        String finalFilename = timestamp + "_" + cleanFilename;

        Path destination = typeDirectory.resolve(finalFilename);
        Files.copy(file.getInputStream(), destination, StandardCopyOption.REPLACE_EXISTING);

        log.info("Document stocké: {} -> {}", originalFilename, destination);

        return new StoredDocument(
                finalFilename,
                destination.toString(),
                file.getSize(),
                documentType,
                LocalDateTime.now());
    }

    /**
     * Liste les documents d'un type donné pour un docket
     */
    public List<StoredDocument> listDocuments(String docketNumber, String documentType) throws IOException {
        Path typeDirectory = getTypeDirectory(docketNumber, documentType);

        if (!Files.exists(typeDirectory)) {
            return List.of();
        }

        try (var stream = Files.list(typeDirectory)) {
            return stream
                    .filter(Files::isRegularFile)
                    .sorted((a, b) -> b.getFileName().toString().compareTo(a.getFileName().toString())) // Plus récent
                                                                                                        // d'abord
                    .map(path -> {
                        try {
                            return new StoredDocument(
                                    path.getFileName().toString(),
                                    path.toString(),
                                    Files.size(path),
                                    documentType,
                                    getFileCreationTime(path));
                        } catch (IOException e) {
                            log.warn("Erreur lecture fichier: {}", path, e);
                            return null;
                        }
                    })
                    .filter(doc -> doc != null)
                    .collect(Collectors.toList());
        }
    }

    /**
     * Supprime un document
     */
    public boolean deleteDocument(String docketNumber, String documentType, String filename) throws IOException {
        Path filePath = getTypeDirectory(docketNumber, documentType).resolve(filename);

        if (Files.exists(filePath)) {
            Files.delete(filePath);
            log.info("Document supprimé: {}", filePath);
            return true;
        }
        return false;
    }

    /**
     * Obtient le répertoire pour un type de document
     */
    private Path getTypeDirectory(String docketNumber, String documentType) {
        return Paths.get(basePath)
                .resolve("dockets")
                .resolve(docketNumber)
                .resolve(documentType.toUpperCase()); // LTA ou POD
    }

    /**
     * Nettoie le nom de fichier des caractères problématiques
     */
    private String cleanFilename(String filename) {
        if (filename == null)
            return "unknown";
        return filename.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    /**
     * Obtient la date de création d'un fichier
     */
    private LocalDateTime getFileCreationTime(Path path) {
        try {
            return LocalDateTime.ofInstant(
                    Files.getLastModifiedTime(path).toInstant(),
                    java.time.ZoneId.systemDefault());
        } catch (IOException e) {
            return LocalDateTime.now();
        }
    }

    /**
     * Représentation d'un document stocké
     */
    public record StoredDocument(
            String filename,
            String path,
            long size,
            String type,
            LocalDateTime createdAt) {
    }
}
