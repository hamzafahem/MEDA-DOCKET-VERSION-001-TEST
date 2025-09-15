package com.example.docket_medaf.Controller;

import java.util.HashMap;
import com.example.docket_medaf.Dto.*;
import com.example.docket_medaf.Service.DocketService;
import com.example.docket_medaf.Service.DocketServiceImpl;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/docket/api/dockets")
@RequiredArgsConstructor
@Slf4j
// @Tag(name = "Docket Management", description = "API pour la gestion des
// dockets")
// @CrossOrigin(origins = { "http://localhost:3000", "http://localhost:8080" })
public class DocketApiController {
    private final DocketService docketService;
    private final DocketServiceImpl docketServiceImpl;

    @Operation(summary = "Lister tous les dockets", description = "Récupère une liste paginée de dockets avec recherche")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Liste récupérée avec succès", content = @Content(schema = @Schema(implementation = PagedResponse.class))),
            @ApiResponse(responseCode = "400", description = "Paramètres invalides")
    })
    @GetMapping
    public ResponseEntity<com.example.docket_medaf.Dto.ApiResponse<PagedResponse<DocketDto>>> list(
            @Parameter(description = "Terme de recherche") @RequestParam(defaultValue = "") String q,
            @Parameter(description = "Numéro de page") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Taille de la page") @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Critère de tri") @RequestParam(defaultValue = "createdAt,desc") String sort) {

        try {
            PagedResponse<DocketDto> result = docketService.list(q, page, size, sort);
            return ResponseEntity
                    .ok(com.example.docket_medaf.Dto.ApiResponse.success("Dockets récupérés avec succès", result));
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des dockets", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(com.example.docket_medaf.Dto.ApiResponse.error("Erreur lors de la récupération des dockets"));
        }
    }

    @Operation(summary = "Obtenir un docket par ID", description = "Récupère les détails d'un docket spécifique")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Docket trouvé", content = @Content(schema = @Schema(implementation = DocketDto.class))),
            @ApiResponse(responseCode = "404", description = "Docket non trouvé")
    })
    // @GetMapping("/{id}")
    // public ResponseEntity<com.example.docket_medaf.Dto.ApiResponse<DocketDto>>
    // get(@PathVariable Long id) {
    // try {
    // DocketDto docket = docketService.get(id);
    // return ResponseEntity
    // .ok(com.example.docket_medaf.Dto.ApiResponse.success("Docket récupéré avec
    // succès", docket));
    // } catch (Exception e) {
    // log.error("Erreur lors de la récupération du docket {}", id, e);
    // return ResponseEntity.status(HttpStatus.NOT_FOUND)
    // .body(com.example.docket_medaf.Dto.ApiResponse.error("Docket non trouvé"));
    // }
    // }

    // @Operation(summary = "Créer un nouveau docket", description = "Crée un
    // nouveau docket avec les informations fournies")
    // @ApiResponses(value = {
    // @ApiResponse(responseCode = "201", description = "Docket créé avec succès"),
    // @ApiResponse(responseCode = "400", description = "Données invalides")
    // })
    @PostMapping
    public ResponseEntity<com.example.docket_medaf.Dto.ApiResponse<DocketDto>> create(
            @Valid @RequestBody DocketCreateRequest request) {
        try {
            DocketDto created = docketService.create(request);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(com.example.docket_medaf.Dto.ApiResponse.success("Docket créé avec succès", created));
        } catch (Exception e) {
            log.error("Erreur lors de la création du docket", e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(com.example.docket_medaf.Dto.ApiResponse.error("Erreur lors de la création du docket"));
        }
    }

    @Operation(summary = "Mettre à jour un docket", description = "Met à jour un docket existant")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Docket mis à jour avec succès"),
            @ApiResponse(responseCode = "404", description = "Docket non trouvé"),
            @ApiResponse(responseCode = "400", description = "Données invalides")
    })
    @PutMapping("/{id}")
    public ResponseEntity<com.example.docket_medaf.Dto.ApiResponse<DocketDto>> update(@PathVariable Long id,
            @Valid @RequestBody DocketUpdateRequest request) {
        try {
            DocketDto updated = docketService.update(id, request);
            return ResponseEntity
                    .ok(com.example.docket_medaf.Dto.ApiResponse.success("Docket mis à jour avec succès", updated));
        } catch (Exception e) {
            log.error("Erreur lors de la mise à jour du docket {}", id, e);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(com.example.docket_medaf.Dto.ApiResponse.error("Docket non trouvé"));
        }
    }

    @Operation(summary = "Supprimer un docket", description = "Supprime un docket par son ID")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Docket supprimé avec succès"),
            @ApiResponse(responseCode = "404", description = "Docket non trouvé")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<com.example.docket_medaf.Dto.ApiResponse<Void>> delete(@PathVariable Long id) {
        try {
            docketService.delete(id);
            return ResponseEntity
                    .ok(com.example.docket_medaf.Dto.ApiResponse.success("Docket supprimé avec succès", null));
        } catch (Exception e) {
            log.error("Erreur lors de la suppression du docket {}", id, e);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(com.example.docket_medaf.Dto.ApiResponse.error("Docket non trouvé"));
        }
    }

    @Operation(summary = "Suppression en lot", description = "Supprime plusieurs dockets en une fois")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Dockets supprimés avec succès"),
            @ApiResponse(responseCode = "400", description = "Liste d'IDs invalide")
    })
    @DeleteMapping("/bulk")
    public ResponseEntity<com.example.docket_medaf.Dto.ApiResponse<Void>> bulkDelete(
            @RequestBody Collection<Long> ids) {
        try {
            if (ids == null || ids.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(com.example.docket_medaf.Dto.ApiResponse.error("Liste d'IDs vide"));
            }

            docketService.bulkDelete(ids);
            return ResponseEntity.ok(com.example.docket_medaf.Dto.ApiResponse
                    .success(ids.size() + " dockets supprimés avec succès", null));
        } catch (Exception e) {
            log.error("Erreur lors de la suppression en lot", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(com.example.docket_medaf.Dto.ApiResponse.error("Erreur lors de la suppression en lot"));
        }
    }

    @Operation(summary = "Export des dockets", description = "Exporte les dockets au format CSV")
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(defaultValue = "") String q) {
        try {
            List<DocketDto> dockets = docketService.export(q);

            // Construction du CSV
            StringBuilder csv = new StringBuilder();
            csv.append(
                    "ID,Numéro Docket,Expéditeur,Destinataire,De,Vers,Vol,Transporteur,Nb Colis,Poids,Statut,Date Création\n");

            for (DocketDto docket : dockets) {
                csv.append(String.format("%d,%s,%s,%s,%s,%s,%s,%s,%d,%.2f,%s,%s\n",
                        docket.getId(),
                        csvEscape(docket.getDocketNumber()),
                        csvEscape(docket.getSender()),
                        csvEscape(docket.getReceiver()),
                        csvEscape(docket.getFromLocation()),
                        csvEscape(docket.getToLocation()),
                        // csvEscape(docket.getFlight() != null ? docket.getFlight() : ""), // Added
                        // null check
                        // csvEscape(docket.getCarrier() != null ? docket.getCarrier() : ""), // Added
                        // null check
                        docket.getPackageCount(),
                        docket.getWeight(),
                        csvEscape(docket.getStatus()),
                        docket.getCreatedAt() != null ? docket.getCreatedAt().toString() : ""));
            }

            byte[] csvBytes = csv.toString().getBytes("UTF-8");

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            headers.setContentDispositionFormData("attachment", "dockets_export.csv");

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(csvBytes);

        } catch (Exception e) {
            log.error("Erreur lors de l'export", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @Operation(summary = "Obtenir l'historique des statuts", description = "Récupère l'historique des statuts d'un docket")
    @GetMapping("/{id}/status-history")
    public ResponseEntity<com.example.docket_medaf.Dto.ApiResponse<List<?>>> getStatusHistory(@PathVariable Long id) {
        try {
            List<?> statusHistory = docketService.findStatusByDocket(id);
            return ResponseEntity.ok(
                    com.example.docket_medaf.Dto.ApiResponse.success("Historique des statuts récupéré", statusHistory));
        } catch (Exception e) {
            log.error("Erreur lors de la récupération de l'historique des statuts pour le docket {}", id, e);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(com.example.docket_medaf.Dto.ApiResponse.error("Docket non trouvé"));
        }
    }

    // @Operation(summary = "Obtenir les documents d'un type", description =
    // "Récupère les documents d'un type spécifique pour un docket")
    // @GetMapping("/{id}/documents/{type}")
    // public ResponseEntity<com.example.docket_medaf.Dto.ApiResponse<List<?>>>
    // getDocumentsByType(@PathVariable Long id,
    // @PathVariable String type) {
    // try {
    // List<?> documents = docketService.findDocsByDocketAndType(id,
    // type.toUpperCase());
    // return ResponseEntity
    // .ok(com.example.docket_medaf.Dto.ApiResponse.success("Documents récupérés",
    // documents));
    // } catch (Exception e) {
    // log.error("Erreur lors de la récupération des documents {} pour le docket
    // {}", type, id, e);
    // return ResponseEntity.status(HttpStatus.NOT_FOUND)
    // .body(com.example.docket_medaf.Dto.ApiResponse.error("Docket non trouvé"));
    // }
    // }

    // @Operation(summary = "Statistiques des dockets", description = "Récupère des
    // statistiques sur les dockets")
    // @GetMapping("/stats")
    // public ResponseEntity<com.example.docket_medaf.Dto.ApiResponse<Map<String,
    // Object>>> getStats() {
    // try {
    // TODO: Implémenter les vraies statistiques
    // Map<String, Object> stats = new HashMap<>();
    // stats.put("totalDockets", 100);
    // stats.put("shippedDockets", 45);
    // stats.put("deliveredDockets", 35);
    // stats.put("pendingDockets", 20);
    // stats.put("averageWeight", 15.5);

    // return ResponseEntity
    // .ok(com.example.docket_medaf.Dto.ApiResponse.success("Statistiques
    // récupérées", stats));
    // } catch (Exception e) {
    // log.error("Erreur lors de la récupération des statistiques", e);
    // return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
    // .body(com.example.docket_medaf.Dto.ApiResponse
    // .error("Erreur lors de la récupération des statistiques"));
    // }
    // }

    @Operation(summary = "Recherche avancée", description = "Recherche avancée avec filtres complexes")
    @PostMapping("/search")
    public ResponseEntity<com.example.docket_medaf.Dto.ApiResponse<PagedResponse<DocketDto>>> advancedSearch(
            @RequestBody Map<String, Object> searchCriteria) {
        try {
            // TODO: Implémenter la recherche avancée
            // Pour l'instant, on renvoie une liste vide
            PagedResponse<DocketDto> emptyResult = new PagedResponse<>(List.of(), 0, 0, 0, 0);
            return ResponseEntity
                    .ok(com.example.docket_medaf.Dto.ApiResponse.success("Recherche effectuée", emptyResult));
        } catch (Exception e) {
            log.error("Erreur lors de la recherche avancée", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(com.example.docket_medaf.Dto.ApiResponse.error("Erreur lors de la recherche"));
        }
    }

    @Operation(summary = "Valider un docket", description = "Valide les données d'un docket")
    @PostMapping("/{id}/validate")
    public ResponseEntity<com.example.docket_medaf.Dto.ApiResponse<Map<String, Object>>> validate(
            @PathVariable Long id) {
        try {
            DocketDto docket = docketService.get(id);

            Map<String, Object> validation = new HashMap<>();
            validation.put("isValid", true);
            validation.put("errors", List.of());
            validation.put("warnings", List.of());

            // TODO: Implémenter la logique de validation réelle

            return ResponseEntity
                    .ok(com.example.docket_medaf.Dto.ApiResponse.success("Validation effectuée", validation));
        } catch (Exception e) {
            log.error("Erreur lors de la validation du docket {}", id, e);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(com.example.docket_medaf.Dto.ApiResponse.error("Docket non trouvé"));
        }
    }

    /**
     * Utilitaire pour échapper les caractères CSV
     */
    private String csvEscape(String value) {
        if (value == null)
            return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    @Operation(summary = "Statistiques des dockets", description = "Récupère des statistiques réelles sur les dockets")
    @GetMapping("/stats")
    public ResponseEntity<com.example.docket_medaf.Dto.ApiResponse<Map<String, Object>>> getStats() {
        try {
            // Récupération des vraies statistiques depuis la base de données
            Map<String, Long> stats = docketServiceImpl.getAllStats();

            Map<String, Object> response = new HashMap<>();
            response.put("totalDockets", stats.get("total"));
            response.put("shippedDockets", stats.get("shipped"));
            response.put("arrivedDockets", stats.get("arrived"));
            response.put("clearedDockets", stats.get("cleared"));
            response.put("deliveredDockets", stats.get("delivered"));
            response.put("transferDockets", stats.get("transfer"));

            // Données supplémentaires utiles
            response.put("lastUpdate", LocalDateTime.now());
            response.put("timestamp", System.currentTimeMillis());

            return ResponseEntity.ok(
                    com.example.docket_medaf.Dto.ApiResponse.success("Statistiques récupérées avec succès", response));
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des statistiques", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(com.example.docket_medaf.Dto.ApiResponse
                            .error("Erreur lors de la récupération des statistiques"));
        }
    }

    @GetMapping("/{id}")
    public String show(@PathVariable Long id, Model model) {
        try {
            DocketDto docket = docketService.get(id);
            List<?> statusHistory = docketService.findStatusByDocket(id);
            List<?> ltaDocuments = docketService.findDocsByDocketAndType(id, "LTA");
            List<?> podDocuments = docketService.findDocsByDocketAndType(id, "POD");

            model.addAttribute("docket", docket);
            model.addAttribute("statuses", statusHistory);
            model.addAttribute("documentsLTA", ltaDocuments);
            model.addAttribute("documentsPOD", podDocuments);
            model.addAttribute("pageTitle", "Dossier " + docket.getDocketNumber());

            // view = templates/dockets/detail.html
            return "dockets/detail";

        } catch (Exception e) {
            log.error("Docket {} introuvable", id, e);
            model.addAttribute("error", "Docket non trouvé");
            return "error";
        }
    }
}