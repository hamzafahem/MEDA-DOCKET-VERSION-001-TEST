package com.example.docket_medaf.Controller;

import java.time.LocalDateTime;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.docket_medaf.Dto.ApiResponse;
import com.example.docket_medaf.Dto.PlannedTIME.PlannedTimelineDto;
import com.example.docket_medaf.Dto.PlannedTIME.StatusValidationDto;
import com.example.docket_medaf.Service.DocketService;
import org.springframework.web.bind.annotation.RequestBody; // ✅ هادا هو الصح

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Controller pour la gestion des timelines de statuts des dockets
 */
@RestController
@RequestMapping("/docket/api/dockets")
@RequiredArgsConstructor
// @Slf4j
public class DocketTimelineController {
    private static final Logger log = LoggerFactory.getLogger(DocketTimelineController.class);

    private final DocketService docketService;

    /**
     * Génère une timeline planifiée sans l'enregistrer (preview)
     * GET /docket/api/dockets/{id}/planned-timeline?ltaDate=2025-09-09T10:00
     */
    @GetMapping("/{id}/planned-timeline")
    public ResponseEntity<ApiResponse<PlannedTimelineDto>> generateTimeline(
            @PathVariable Long id,
            @RequestParam("ltaDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime ltaDate) {

        try {
            PlannedTimelineDto timeline = docketService.generatePlannedTimeline(id, ltaDate);
            return ResponseEntity.ok(
                    ApiResponse.success("Timeline générée avec succès", timeline));
        } catch (Exception e) {
            log.error("Erreur génération timeline pour docket {}", id, e);
            return ResponseEntity.badRequest().body(
                    ApiResponse.error("Erreur lors de la génération: " + e.getMessage()));
        }
    }

    /**
     * Applique et persiste la timeline automatique
     * POST /docket/api/dockets/{id}/apply-timeline?overwrite=true
     * Body: { "ltaDate": "2025-09-09T10:00" }
     */
    @PostMapping("/{id}/apply-timeline")
    public ResponseEntity<ApiResponse<PlannedTimelineDto>> applyTimeline(
            @PathVariable Long id,
            @RequestParam(value = "overwrite", defaultValue = "false") boolean overwrite,
            @Valid @RequestBody ApplyTimelineRequest request) {

        try {
            PlannedTimelineDto appliedTimeline = docketService.applyAutoStatusProgression(
                    id, request.ltaDate(), overwrite);
            return ResponseEntity.ok(
                    ApiResponse.success("Timeline appliquée avec succès", appliedTimeline));
        } catch (Exception e) {
            log.error("Erreur application timeline pour docket {}", id, e);
            return ResponseEntity.badRequest().body(
                    ApiResponse.error("Erreur lors de l'application: " + e.getMessage()));
        }
    }

    /**
     * Valide manuellement un statut à une date donnée
     * POST /docket/api/dockets/{id}/validate-status
     * Body: { "statusName": "Cleared", "validatedAt": "2025-09-15T14:30" }
     */
    @PostMapping("/{id}/validate-status")
    public ResponseEntity<ApiResponse<Void>> validateStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusValidationDto validation) {

        try {
            docketService.validateStatus(id, validation);
            return ResponseEntity.ok(
                    ApiResponse.success("Statut validé avec succès", null));
        } catch (Exception e) {
            log.error("Erreur validation statut pour docket {}", id, e);
            return ResponseEntity.badRequest().body(
                    ApiResponse.error("Erreur lors de la validation: " + e.getMessage()));
        }
    }

    /**
     * DTO pour la requête d'application de timeline
     */
    public record ApplyTimelineRequest(
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime ltaDate) {
    }
}
