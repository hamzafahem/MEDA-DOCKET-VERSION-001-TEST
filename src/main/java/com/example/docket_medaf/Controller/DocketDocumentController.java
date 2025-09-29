package com.example.docket_medaf.Controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.FileSystemResource;
import org.springframework.web.multipart.MultipartFile;
import com.example.docket_medaf.Entity.Docket;
import com.example.docket_medaf.Entity.Document;
import com.example.docket_medaf.Repository.DocketRepository;
import com.example.docket_medaf.Service.DocumentStorageService;
import com.example.docket_medaf.Service.DocumentStorageService.StoredDocument;
import com.example.docket_medaf.Service.document.DocumentService;
import com.example.docket_medaf.Dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.io.File;
import java.net.URLEncoder;
import java.util.List;

/**
 * Controller pour la gestion des documents LTA/POD
 */
@RestController
@RequestMapping("/docket/api/dockets")
@RequiredArgsConstructor
@Slf4j
public class DocketDocumentController {
    private final DocketRepository docketRepository;
    private final DocumentStorageService documentStorageService;
    private final DocumentService documentService;
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DocumentStorageService.class);

    /**
     * Liste les documents d'un type donné pour un docket
     * GET /docket/api/dockets/{id}/documents/{type}
     */
    @GetMapping("/{id}/documents/{type}")
    public ResponseEntity<ApiResponse<List<StoredDocument>>> listDocuments(
            @PathVariable Long id,
            @PathVariable String type) {

        try {
            Docket docket = findDocketOrThrow(id);

            if (!isValidDocumentType(type)) {
                return ResponseEntity.badRequest().body(
                        ApiResponse.error("Type de document invalide. Utilisez 'LTA' ou 'POD'"));
            }

            List<StoredDocument> documents = documentStorageService.listDocuments(
                    docket.getDocketNumber(), type.toUpperCase());

            return ResponseEntity.ok(
                    ApiResponse.success("Documents récupérés", documents));

        } catch (Exception e) {
            log.error("Erreur récupération documents {} pour docket {}", type, id, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    ApiResponse.error("Erreur lors de la récupération des documents"));
        }
    }

    /**
     * Upload un document LTA ou POD
     * POST /docket/api/dockets/{id}/documents
     * Form data: type=LTA&file=...
     */
    @PostMapping(value = "/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<StoredDocument>> uploadDocument(
            @PathVariable Long id,
            @RequestParam("type") String type,
            @RequestPart("file") MultipartFile file) {

        try {
            Docket docket = findDocketOrThrow(id);

            if (!isValidDocumentType(type)) {
                return ResponseEntity.badRequest().body(
                        ApiResponse.error("Type de document invalide. Utilisez 'LTA' ou 'POD'"));
            }

            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body(
                        ApiResponse.error("Le fichier est vide"));
            }

            // Vérifier la taille (exemple: max 10MB)
            if (file.getSize() > 10 * 1024 * 1024) {
                return ResponseEntity.badRequest().body(
                        ApiResponse.error("Le fichier dépasse la taille maximale de 10MB"));
            }

            StoredDocument storedDoc = documentStorageService.storeDocument(
                    docket.getDocketNumber(), type.toUpperCase(), file);

            log.info("Document {} uploadé pour docket {}: {}",
                    type, docket.getDocketNumber(), storedDoc.filename());

            return ResponseEntity.ok(
                    ApiResponse.success("Document uploadé avec succès", storedDoc));

        } catch (IOException e) {
            log.error("Erreur I/O upload document {} pour docket {}", type, id, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    ApiResponse.error("Erreur lors du stockage du fichier"));
        } catch (Exception e) {
            log.error("Erreur upload document {} pour docket {}", type, id, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    ApiResponse.error("Erreur lors de l'upload: " + e.getMessage()));
        }
    }

    /**
     * Télécharge un document
     * GET /docket/api/dockets/{id}/download?path=...
     */
    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> downloadDocument(
            @PathVariable Long id,
            @RequestParam("path") String filePath) {

        try {
            // Vérification de sécurité: s'assurer que le docket existe
            findDocketOrThrow(id);

            File file = new File(filePath);
            if (!file.exists() || !file.isFile()) {
                return ResponseEntity.notFound().build();
            }

            // Vérification de sécurité: le fichier doit être dans le dossier de stockage
            if (!file.getAbsolutePath().contains("/dockets/")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }

            FileSystemResource resource = new FileSystemResource(file);

            String encodedFilename = URLEncoder.encode(file.getName(), StandardCharsets.UTF_8);

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename*=UTF-8''" + encodedFilename)
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .contentLength(file.length())
                    .body(resource);

        } catch (Exception e) {
            log.error("Erreur téléchargement document pour docket {}", id, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Supprime un document
     * DELETE /docket/api/dockets/{id}/documents/{type}/{filename}
     */
    @DeleteMapping("/{id}/documents/{type}/{filename}")
    public ResponseEntity<ApiResponse<Void>> deleteDocument(
            @PathVariable Long id,
            @PathVariable String type,
            @PathVariable String filename) {

        try {
            Docket docket = findDocketOrThrow(id);

            if (!isValidDocumentType(type)) {
                return ResponseEntity.badRequest().body(
                        ApiResponse.error("Type de document invalide"));
            }

            boolean deleted = documentStorageService.deleteDocument(
                    docket.getDocketNumber(), type.toUpperCase(), filename);

            if (deleted) {
                return ResponseEntity.ok(
                        ApiResponse.success("Document supprimé avec succès", null));
            } else {
                return ResponseEntity.notFound().build();
            }

        } catch (Exception e) {
            log.error("Erreur suppression document {} pour docket {}", filename, id, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    ApiResponse.error("Erreur lors de la suppression"));
        }
    }

    /**
     * Trouve un docket ou lance une exception
     */
    private Docket findDocketOrThrow(Long id) {
        return docketRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Docket introuvable: " + id));
    }

    /**
     * Valide le type de document
     */
    private boolean isValidDocumentType(String type) {
        return "LTA".equalsIgnoreCase(type) || "POD".equalsIgnoreCase(type);
    }

}
