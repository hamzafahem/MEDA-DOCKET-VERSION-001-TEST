package com.example.docket_medaf.Controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.example.docket_medaf.Service.importt.DocketExcelImportService;
import com.example.docket_medaf.Service.importt.DocketExcelImportService.ImportResult;

@RestController
@RequestMapping("/api/dockets")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class DocketImportController {

    private final DocketExcelImportService importService;

    /**
     * Endpoint principal d'import - LOGIQUE ANTI-REDONDANCE INTÉGRÉE
     */
    @PostMapping("/import")
    public ResponseEntity<?> importExcel(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "strategy", defaultValue = "smart-update") String strategy) {

        log.info("Début de l'import du fichier: {} (taille: {} bytes, stratégie: {})",
                file.getOriginalFilename(), file.getSize(), strategy);

        try {
            // Validation de base
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body(
                        createErrorResponse("Le fichier est vide"));
            }

            if (file.getSize() > 50 * 1024 * 1024) { // Limite 50MB
                return ResponseEntity.badRequest().body(
                        createErrorResponse("Le fichier est trop volumineux (max 50MB)"));
            }

            // Valider la stratégie
            if (!Arrays.asList("smart-update", "skip-existing", "overwrite").contains(strategy)) {
                return ResponseEntity.badRequest().body(
                        createErrorResponse("Stratégie invalide. Utilisez: smart-update, skip-existing, ou overwrite"));
            }

            // IMPORT INTELLIGENT avec stratégie choisie
            ImportResult result = importService.importDockets(file, strategy);

            // Enrichir la réponse avec des informations utiles
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("strategy", strategy);
            response.put("created", result.created());
            response.put("updated", result.updated());
            response.put("skipped", result.skipped());
            response.put("errors", result.errors());
            response.put("metadata", result.metadata());
            response.put("details", result.details());
            response.put("processingTimeMs", result.processingTimeMs());
            response.put("rowsPerSecond", result.rowsPerSecond());
            response.put("importTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")));

            // Statistiques utiles
            int totalProcessed = result.created() + result.updated() + result.skipped();
            response.put("totalProcessed", totalProcessed);
            response.put("successRate",
                    totalProcessed > 0
                            ? String.format("%.1f%%",
                                    ((double) (result.created() + result.updated()) / totalProcessed) * 100)
                            : "0%");

            // Message de résumé selon la stratégie
            String message = createStrategyMessage(strategy, result);
            response.put("message", message);

            log.info(
                    "Import terminé - Fichier: {}, Stratégie: {}, Créés: {}, Mis à jour: {}, Ignorés: {}, Erreurs: {}, Temps: {}ms",
                    file.getOriginalFilename(), strategy, result.created(), result.updated(),
                    result.skipped(), result.errors().size(), result.processingTimeMs());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Erreur lors de l'import du fichier: {}", file.getOriginalFilename(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("Erreur interne du serveur: " + e.getMessage()));
        }
    }

    private String createStrategyMessage(String strategy, ImportResult result) {
        switch (strategy) {
            case "smart-update":
                return String.format(
                        "Smart Update terminé! %d créés, %d complétés (données manquantes), %d ignorés (déjà complets)",
                        result.created(), result.updated(), result.skipped());
            case "skip-existing":
                return String.format(
                        "Import avec skip terminé! %d créés, %d ignorés (déjà existants)",
                        result.created(), result.skipped());
            case "overwrite":
                return String.format(
                        "Import avec overwrite terminé! %d créés, %d remplacés, %d ignorés",
                        result.created(), result.updated(), result.skipped());
            default:
                return String.format(
                        "Import terminé! %d créés, %d mis à jour, %d ignorés",
                        result.created(), result.updated(), result.skipped());
        }
    }

    /**
     * Endpoint pour tester la connectivité avec informations détaillées
     */
    @GetMapping("/import/ping")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> ping() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "OK");
        response.put("message", "Service d'import de dockets opérationnel");
        response.put("timestamp", LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")));
        response.put("supportedFormats", new String[] { ".xlsx", ".xls" });
        response.put("maxFileSize", "50MB");
        response.put("features", new String[] {
                "Anti-redondance intelligente",
                "Mise à jour sélective",
                "Support colonnes Casa",
                "Validation des dates",
                "Gestion des statuts automatique",
                "Traitement par batch pour performance",
                "Métriques de performance"
        });
        return ResponseEntity.ok(response);
    }

    /**
     * HEAD request pour les tests de connectivité
     */
    @RequestMapping(value = "/import", method = RequestMethod.HEAD)
    public ResponseEntity<Void> headImport() {
        return ResponseEntity.ok().build();
    }

    /**
     * OPTIONS request pour CORS
     */
    @RequestMapping(value = "/import", method = RequestMethod.OPTIONS)
    public ResponseEntity<Void> optionsImport() {
        return ResponseEntity.ok().build();
    }

    /**
     * Endpoint pour obtenir des statistiques d'import
     */
    @GetMapping("/import/stats")
    public ResponseEntity<Map<String, Object>> getImportStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("lastImport", "Non disponible - implémentez cette fonctionnalité");
        stats.put("totalDockets", "Connectez votre DocketRepository pour obtenir le count");
        stats.put("availableColumns", new String[] {
                "Docket N", "Date", "Date Arrived", "Date Transfered", "Cleared",
                "Delivered", "Sender", "Flight", "Carrier", "N of Package", "Weight",
                "Shipped (Casa)", "Arrived to final destination (Casa)",
                "Transfer To WH (Casa)", "Cleared (Casa)", "Delivered (Casa)"
        });
        stats.put("antiRedundancyEnabled", true);
        stats.put("smartUpdateEnabled", true);
        stats.put("batchProcessingEnabled", true);
        stats.put("maxFileSize", "50MB");
        stats.put("batchSize", 100);
        stats.put("supportedDateFormats", new String[] {
                "dd/MM/yyyy HH:mm",
                "dd/MM/yyyy",
                "yyyy-MM-dd HH:mm:ss",
                "yyyy-MM-dd",
                "MM/dd/yyyy"
        });
        return ResponseEntity.ok(stats);
    }

    /**
     * Endpoint de santé pour vérifier que le service fonctionne
     */
    @GetMapping("/import/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> health = new HashMap<>();
        health.put("status", "UP");
        health.put("service", "DocketImportService");
        health.put("timestamp", LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")));
        health.put("version", "2.0");
        health.put("features", new String[] {
                "Batch processing",
                "Performance metrics",
                "Smart anti-redundancy",
                "Enhanced error handling"
        });
        return ResponseEntity.ok(health);
    }

    /**
     * Nouvel endpoint pour obtenir un exemple de format de fichier Excel
     */
    @GetMapping("/import/template")
    public ResponseEntity<Map<String, Object>> getExcelTemplate() {
        Map<String, Object> template = new HashMap<>();
        template.put("requiredColumns", new String[] { "Docket N" });
        template.put("optionalColumns", new String[] {
                "Date", "Date Arrived", "Date Transfered", "Cleared", "Delivered",
                "Sender", "Flight", "Carrier", "N of Package", "Weight"
        });
        template.put("casaColumns", new String[] {
                "Shipped (Casa)", "Arrived to final destination (Casa)",
                "Transfer To WH (Casa)", "Cleared (Casa)", "Delivered (Casa)"
        });
        template.put("dateFormats", new String[] {
                "dd/MM/yyyy HH:mm (recommended)",
                "dd/MM/yyyy",
                "yyyy-MM-dd HH:mm:ss",
                "yyyy-MM-dd",
                "MM/dd/yyyy"
        });
        template.put("examples", Map.of(
                "Docket N", "DKT-2024-001",
                "Date", "15/01/2024 14:30",
                "Sender", "ACME Corp",
                "N of Package", "5",
                "Weight", "125.5"));
        return ResponseEntity.ok(template);
    }

    /**
     * Méthode utilitaire pour créer des réponses d'erreur standardisées
     */
    private Map<String, Object> createErrorResponse(String message) {
        Map<String, Object> errorResponse = new HashMap<>();
        errorResponse.put("success", false);
        errorResponse.put("error", message);
        errorResponse.put("timestamp", LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")));
        errorResponse.put("created", 0);
        errorResponse.put("updated", 0);
        errorResponse.put("skipped", 0);
        errorResponse.put("processingTimeMs", 0);
        return errorResponse;
    }
}