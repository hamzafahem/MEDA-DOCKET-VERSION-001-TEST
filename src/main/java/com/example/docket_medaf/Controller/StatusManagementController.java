package com.example.docket_medaf.Controller;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.example.docket_medaf.Dto.ApiResponse;
import com.example.docket_medaf.Entity.Status;
import com.example.docket_medaf.Entity.StatusChangeLog;
import com.example.docket_medaf.Service.StatusTrackingService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequiredArgsConstructor
@Slf4j
public class StatusManagementController {
    private final StatusTrackingService statusTrackingService;

    /**
     * Met à jour un statut manuellement (SHIPPED ou DELIVERED seulement)
     * POST /docket/api/dockets/{id}/status/manual
     */
    @PostMapping("/{id}/status/manual")
    public ResponseEntity<ApiResponse<String>> updateManualStatus(
            @PathVariable Long id,
            @Valid @RequestBody ManualStatusUpdateRequest request,
            HttpServletRequest httpRequest) {

        try {
            // Valider que le statut peut être modifié manuellement
            StatusTrackingService.StatusType statusType = StatusTrackingService.StatusType
                    .valueOf(request.statusType());

            if (!statusType.isUserEditable()) {
                return ResponseEntity.badRequest().body(
                        ApiResponse.error("Le statut '" + statusType.getDisplayName() +
                                "' ne peut pas être modifié manuellement"));
            }

            // TODO: Récupérer l'ID utilisateur depuis le contexte de sécurité
            Long userId = 1L; // Pour l'instant, utilisateur par défaut

            statusTrackingService.updateManualStatus(id, statusType, request.dateTime(), userId);

            return ResponseEntity.ok(
                    ApiResponse.success("Statut " + statusType.getDisplayName() + " mis à jour avec succès", null));

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(
                    ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            log.error("Erreur mise à jour statut manuel pour docket {}", id, e);
            return ResponseEntity.internalServerError().body(
                    ApiResponse.error("Erreur lors de la mise à jour du statut"));
        }
    }

    /**
     * Récupère l'historique complet des changements de statuts
     * GET /docket/api/dockets/{id}/status/history
     */
    @GetMapping("/{id}/status/history")
    public ResponseEntity<ApiResponse<List<StatusChangeLog>>> getStatusHistory(@PathVariable Long id) {
        try {
            List<StatusChangeLog> history = statusTrackingService.getCompleteStatusHistory(id);
            return ResponseEntity.ok(
                    ApiResponse.success("Historique des changements récupéré", history));
        } catch (Exception e) {
            log.error("Erreur récupération historique pour docket {}", id, e);
            return ResponseEntity.internalServerError().body(
                    ApiResponse.error("Erreur lors de la récupération de l'historique"));
        }
    }

    /**
     * Récupère les statuts actuels d'un docket
     * GET /docket/api/dockets/{id}/status/current
     */
    @GetMapping("/{id}/status/current")
    public ResponseEntity<ApiResponse<List<Status>>> getCurrentStatuses(@PathVariable Long id) {
        try {
            List<Status> statuses = statusTrackingService.getCurrentStatuses(id);
            return ResponseEntity.ok(
                    ApiResponse.success("Statuts actuels récupérés", statuses));
        } catch (Exception e) {
            log.error("Erreur récupération statuts pour docket {}", id, e);
            return ResponseEntity.internalServerError().body(
                    ApiResponse.error("Erreur lors de la récupération des statuts"));
        }
    }

    /**
     * Récupère les statuts modifiables par l'utilisateur
     * GET /docket/api/dockets/status/editable
     */
    @GetMapping("/status/editable")
    public ResponseEntity<ApiResponse<List<StatusTrackingService.StatusType>>> getEditableStatuses() {
        try {
            List<StatusTrackingService.StatusType> editableStatuses = statusTrackingService.getEditableStatuses();
            return ResponseEntity.ok(
                    ApiResponse.success("Statuts modifiables récupérés", editableStatuses));
        } catch (Exception e) {
            log.error("Erreur récupération statuts modifiables", e);
            return ResponseEntity.internalServerError().body(
                    ApiResponse.error("Erreur lors de la récupération des statuts modifiables"));
        }
    }

    /**
     * Récupère les statistiques de tracking pour un docket
     * GET /docket/api/dockets/{id}/status/stats
     */
    @GetMapping("/{id}/status/stats")
    public ResponseEntity<ApiResponse<StatusTrackingService.StatusTrackingStats>> getTrackingStats(
            @PathVariable Long id) {
        try {
            StatusTrackingService.StatusTrackingStats stats = statusTrackingService.getTrackingStats(id);
            return ResponseEntity.ok(
                    ApiResponse.success("Statistiques de tracking récupérées", stats));
        } catch (Exception e) {
            log.error("Erreur récupération statistiques pour docket {}", id, e);
            return ResponseEntity.internalServerError().body(
                    ApiResponse.error("Erreur lors de la récupération des statistiques"));
        }
    }

    /**
     * Prévisualise l'impact d'un changement de statut manuel
     * POST /docket/api/dockets/{id}/status/preview
     */
    @PostMapping("/{id}/status/preview")
    public ResponseEntity<ApiResponse<Map<String, Object>>> previewStatusUpdate(
            @PathVariable Long id,
            @Valid @RequestBody ManualStatusUpdateRequest request) {

        try {
            StatusTrackingService.StatusType statusType = StatusTrackingService.StatusType
                    .valueOf(request.statusType());

            Map<String, Object> preview = new HashMap<>();
            preview.put("statusName", statusType.getDisplayName());
            preview.put("newDateTime", request.dateTime());
            preview.put("isUserEditable", statusType.isUserEditable());

            // Si c'est SHIPPED, calculer l'impact sur les autres statuts
            if (statusType == StatusTrackingService.StatusType.SHIPPED) {
                preview.put("willRecalculateIntermediate", true);
                preview.put("affectedStatuses", List.of(
                        "Arrived to final destination",
                        "Transfer To WH",
                        "Cleared"));
            } else {
                preview.put("willRecalculateIntermediate", false);
                preview.put("affectedStatuses", List.of());
            }

            return ResponseEntity.ok(
                    ApiResponse.success("Prévisualisation générée", preview));

        } catch (Exception e) {
            return ResponseEntity.badRequest().body(
                    ApiResponse.error("Erreur lors de la prévisualisation: " + e.getMessage()));
        }
    }

    /**
     * DTO pour les requêtes de mise à jour manuelle
     */
    public record ManualStatusUpdateRequest(
            String statusType, // "SHIPPED" ou "DELIVERED"
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dateTime) {
    }
}
