package com.example.docket_medaf.Controller;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.docket_medaf.Dto.ApiResponse;
import com.example.docket_medaf.Entity.Docket;
import com.example.docket_medaf.Entity.Status;
import com.example.docket_medaf.Repository.DocketRepository;
import com.example.docket_medaf.Repository.StatusRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Controller pour lookup rapide des statuts par numéro docket
 */
@RestController
@RequestMapping("/docket/api/lookup")
@RequiredArgsConstructor
@Slf4j
public class DocketStatusLookupController {
    private final DocketRepository docketRepository;
    private final StatusRepository statusRepository;

    /**
     * Récupère tous les statuts d'un docket par son numéro
     * GET /docket/api/lookup/{docketNumber}/status
     * 
     * Exemple: GET /docket/api/lookup/DCK000001/status
     * 
     * Response:
     * {
     * "success": true,
     * "message": "Statuts trouvés",
     * "data": {
     * "docketNumber": "DCK000001",
     * "docketId": 123,
     * "currentStatus": "In Transit",
     * "statuses": [
     * {
     * "statusName": "Shipped",
     * "date": "2025-01-15T09:00:00",
     * "source": "MANUAL"
     * },
     * {
     * "statusName": "Arrived to final destination",
     * "date": "2025-01-22T14:30:00",
     * "source": "AUTO"
     * }
     * ],
     * "totalStatuses": 2
     * }
     * }
     */
    @GetMapping("/{docketNumber}/status")
    public ResponseEntity<ApiResponse<DocketStatusResponse>> getDocketStatus(
            @PathVariable String docketNumber) {

        try {
            // 1. Chercher le docket par numéro
            Optional<Docket> docketOpt = docketRepository.findByDocketNumber(docketNumber);

            if (docketOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }

            Docket docket = docketOpt.get();

            // 2. Récupérer tous les statuts ordonnés par date
            List<Status> statuses = statusRepository.findByDocketIdOrderByDateAsc(docket.getId());

            // 3. Convertir en DTO
            List<StatusInfo> statusInfos = statuses.stream()
                    .map(status -> new StatusInfo(
                            status.getStatusName(),
                            status.getDate(),
                            determineStatusSource(status.getStatusName()),
                            status.getValidatedByUser() != null ? status.getValidatedByUser().getUsername() : null))
                    .toList();

            // 4. Construire la réponse
            DocketStatusResponse response = new DocketStatusResponse(
                    docket.getDocketNumber(),
                    docket.getId(),
                    docket.getStatus(), // Statut principal actuel
                    statusInfos,
                    statusInfos.size(),
                    docket.getCreatedAt(),
                    docket.getUpdatedAt());

            return ResponseEntity.ok(
                    ApiResponse.success("Statuts trouvés pour docket " + docketNumber, response));

        } catch (Exception e) {
            log.error("Erreur lors de la récupération des statuts pour docket {}", docketNumber, e);
            return ResponseEntity.internalServerError().body(
                    ApiResponse.error("Erreur lors de la récupération des statuts"));
        }
    }

    /**
     * Version simplifiée qui renvoie juste la liste des statuts
     * GET /docket/api/lookup/{docketNumber}/status/simple
     * 
     * Response:
     * {
     * "success": true,
     * "data": [
     * {
     * "status": "Shipped",
     * "date": "2025-01-15T09:00:00"
     * },
     * {
     * "status": "Arrived to final destination",
     * "date": "2025-01-22T14:30:00"
     * }
     * ]
     * }
     */
    @GetMapping("/{docketNumber}/status/simple")
    public ResponseEntity<ApiResponse<List<SimpleStatusInfo>>> getDocketStatusSimple(
            @PathVariable String docketNumber) {

        try {
            Optional<Docket> docketOpt = docketRepository.findByDocketNumber(docketNumber);

            if (docketOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }

            List<Status> statuses = statusRepository.findByDocketIdOrderByDateAsc(docketOpt.get().getId());

            List<SimpleStatusInfo> simpleStatuses = statuses.stream()
                    .map(status -> new SimpleStatusInfo(status.getStatusName(), status.getDate()))
                    .toList();

            return ResponseEntity.ok(
                    ApiResponse.success("Statuts récupérés", simpleStatuses));

        } catch (Exception e) {
            log.error("Erreur lors de la récupération simple des statuts pour docket {}", docketNumber, e);
            return ResponseEntity.internalServerError().body(
                    ApiResponse.error("Erreur lors de la récupération des statuts"));
        }
    }

    /**
     * Vérifie le statut actuel seulement
     * GET /docket/api/lookup/{docketNumber}/current
     */
    @GetMapping("/{docketNumber}/current")
    public ResponseEntity<ApiResponse<CurrentStatusInfo>> getCurrentStatus(
            @PathVariable String docketNumber) {

        try {
            Optional<Docket> docketOpt = docketRepository.findByDocketNumber(docketNumber);

            if (docketOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }

            Docket docket = docketOpt.get();

            // Récupérer le dernier statut
            Optional<Status> latestStatusOpt = statusRepository
                    .findTopByDocketIdOrderByDateDesc(docket.getId());

            CurrentStatusInfo currentInfo = new CurrentStatusInfo(
                    docket.getDocketNumber(),
                    docket.getId(),
                    docket.getStatus(),
                    latestStatusOpt.map(Status::getDate).orElse(null),
                    latestStatusOpt
                            .map(s -> s.getValidatedByUser() != null ? s.getValidatedByUser().getUsername() : null)
                            .orElse(null));

            return ResponseEntity.ok(
                    ApiResponse.success("Statut actuel récupéré", currentInfo));

        } catch (Exception e) {
            log.error("Erreur lors de la récupération du statut actuel pour docket {}", docketNumber, e);
            return ResponseEntity.internalServerError().body(
                    ApiResponse.error("Erreur lors de la récupération du statut actuel"));
        }
    }

    /**
     * Détermine si un statut est manuel ou automatique
     */
    private String determineStatusSource(String statusName) {
        if ("Shipped".equals(statusName) || "Delivered".equals(statusName)) {
            return "MANUAL";
        }
        return "AUTO";
    }

    // DTOs pour les réponses
    public record DocketStatusResponse(
            String docketNumber,
            Long docketId,
            String currentStatus,
            List<StatusInfo> statuses,
            int totalStatuses,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
    }

    public record StatusInfo(
            String statusName,
            LocalDateTime date,
            String source, // MANUAL ou AUTO
            String validatedBy) {
    }

    public record SimpleStatusInfo(
            String status,
            LocalDateTime date) {
    }

    public record CurrentStatusInfo(
            String docketNumber,
            Long docketId,
            String currentStatus,
            LocalDateTime lastUpdateDate,
            String lastUpdatedBy) {
    }

}
