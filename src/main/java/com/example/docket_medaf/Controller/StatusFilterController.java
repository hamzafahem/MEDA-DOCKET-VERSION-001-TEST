package com.example.docket_medaf.Controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.docket_medaf.Dto.ApiResponse;
import com.example.docket_medaf.Dto.DocketDto;
import com.example.docket_medaf.Dto.PagedResponse;
import com.example.docket_medaf.Service.DocketServiceImpl;
import com.example.docket_medaf.Service.DocketServiceImpl.StatusInfoDto;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/docket/api/dockets")
@RequiredArgsConstructor
@Slf4j
public class StatusFilterController {

    // ✅ Utilisez DocketServiceImpl directement
    private final DocketServiceImpl docketService;

    /**
     * API améliorée pour filtrer les dockets par statut avec recherche
     * GET /docket/api/dockets/filter?status=Shipped&q=casablanca&page=0&size=20
     */
    @GetMapping("/filter")
    public ResponseEntity<ApiResponse<PagedResponse<DocketDto>>> filterByStatus(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {

        try {
            PagedResponse<DocketDto> result = docketService.filterDockets(status, q, page, size, sort);

            return ResponseEntity.ok(
                    ApiResponse.success("Dockets filtrés avec succès", result));

        } catch (Exception e) {
            log.error("Erreur lors du filtrage des dockets par statut: {}", status, e);
            return ResponseEntity.badRequest().body(
                    ApiResponse.error("Erreur lors du filtrage: " + e.getMessage()));
        }
    }

    /**
     * Récupère la liste des statuts disponibles avec leurs compteurs
     * GET /docket/api/dockets/available-statuses
     */
    @GetMapping("/available-statuses")
    public ResponseEntity<ApiResponse<List<StatusCount>>> getAvailableStatuses() {
        try {
            List<StatusCount> statusCounts = docketService.getStatusCounts();
            return ResponseEntity.ok(
                    ApiResponse.success("Statuts disponibles récupérés", statusCounts));
        } catch (Exception e) {
            log.error("Erreur récupération statuts disponibles", e);
            return ResponseEntity.badRequest().body(
                    ApiResponse.error("Erreur lors de la récupération des statuts"));
        }
    }

    /**
     * Recherche rapide par statut et terme
     * GET /docket/api/dockets/quick-search?term=235-123456&status=Shipped
     */
    @GetMapping("/quick-search")
    public ResponseEntity<ApiResponse<List<DocketDto>>> quickSearch(
            @RequestParam String term,
            @RequestParam(required = false) String status) {

        try {
            List<DocketDto> results = docketService.quickSearch(term, status);
            return ResponseEntity.ok(
                    ApiResponse.success("Recherche effectuée", results));
        } catch (Exception e) {
            log.error("Erreur recherche rapide: term={}, status={}", term, status, e);
            return ResponseEntity.badRequest().body(
                    ApiResponse.error("Erreur lors de la recherche"));
        }
    }

    /**
     * Récupère les statuts avec informations de validation
     * GET /docket/api/dockets/{id}/status-with-validation
     */
    @GetMapping("/{id}/status-with-validation")
    public ResponseEntity<ApiResponse<List<StatusInfoDto>>> getStatusWithValidation(
            @PathVariable Long id) {
        try {
            List<StatusInfoDto> statuses = docketService.getStatusesWithValidationInfo(id);
            return ResponseEntity.ok(
                    ApiResponse.success("Statuts avec validation récupérés", statuses));
        } catch (Exception e) {
            log.error("Erreur récupération statuts avec validation pour docket {}", id, e);
            return ResponseEntity.badRequest().body(
                    ApiResponse.error("Erreur lors de la récupération des statuts avec validation"));
        }
    }

    /**
     * Filtrage avancé avec tous les critères
     * GET
     * /docket/api/dockets/advanced-filter?status=Shipped&dateFrom=2024-01-01T00:00&dateTo=2024-12-31T23:59
     */
    @GetMapping("/advanced-filter")
    public ResponseEntity<ApiResponse<PagedResponse<DocketDto>>> advancedFilter(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dateTo,
            @RequestParam(required = false) Double weightMin,
            @RequestParam(required = false) Double weightMax,
            @RequestParam(required = false) String fromLocation,
            @RequestParam(required = false) String toLocation,
            @RequestParam(required = false) String carrier,
            @RequestParam(required = false) String validation,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {

        try {
            PagedResponse<DocketDto> result = docketService.advancedFilter(
                    status, q, dateFrom, dateTo, weightMin, weightMax,
                    fromLocation, toLocation, carrier, validation, page, size, sort);

            return ResponseEntity.ok(
                    ApiResponse.success("Filtrage avancé effectué", result));

        } catch (Exception e) {
            log.error("Erreur lors du filtrage avancé", e);
            return ResponseEntity.badRequest().body(
                    ApiResponse.error("Erreur lors du filtrage avancé: " + e.getMessage()));
        }
    }

    /**
     * Récupère les dockets avec statuts validés
     * GET /docket/api/dockets/with-validated-statuses
     */
    @GetMapping("/with-validated-statuses")
    public ResponseEntity<ApiResponse<List<DocketDto>>> getDocketsWithValidatedStatuses() {
        try {
            List<DocketDto> dockets = docketService.findDocketsWithValidatedStatuses();
            return ResponseEntity.ok(
                    ApiResponse.success("Dockets avec statuts validés récupérés", dockets));
        } catch (Exception e) {
            log.error("Erreur récupération dockets avec statuts validés", e);
            return ResponseEntity.badRequest().body(
                    ApiResponse.error("Erreur lors de la récupération"));
        }
    }

    // ===== DTO POUR LES COMPTEURS DE STATUTS =====
    public static class StatusCount {
        private String statusName;
        private Long count;
        private String displayName;
        private String badgeClass;

        public StatusCount(String statusName, Long count) {
            this.statusName = statusName;
            this.count = count;
            this.displayName = getDisplayName(statusName);
            this.badgeClass = getBadgeClass(statusName);
        }

        private String getDisplayName(String status) {
            if (status == null)
                return "Inconnu";

            return switch (status.toLowerCase()) {
                case "shipped" -> "Expédié";
                case "arrived to final destination" -> "Arrivé à destination";
                case "transfer to wh" -> "Transfert vers entrepôt";
                case "cleared" -> "Dédouané";
                case "delivered" -> "Livré";
                default -> status;
            };
        }

        private String getBadgeClass(String status) {
            if (status == null)
                return "status-pending";

            return switch (status.toLowerCase()) {
                case "shipped" -> "status-shipped";
                case "arrived to final destination" -> "status-arrived";
                case "transfer to wh" -> "status-transfer";
                case "cleared" -> "status-cleared";
                case "delivered" -> "status-delivered";
                default -> "status-pending";
            };
        }

        // Getters
        public String getStatusName() {
            return statusName;
        }

        public Long getCount() {
            return count;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getBadgeClass() {
            return badgeClass;
        }
    }
}