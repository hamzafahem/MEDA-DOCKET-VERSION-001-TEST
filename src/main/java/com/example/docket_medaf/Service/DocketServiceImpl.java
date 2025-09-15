package com.example.docket_medaf.Service;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.example.docket_medaf.Controller.StatusFilterController;
import com.example.docket_medaf.Dto.DataGridRequest;
import com.example.docket_medaf.Dto.DataGridResponse;
import com.example.docket_medaf.Dto.DocketCreateRequest;
import com.example.docket_medaf.Dto.DocketDto;
import com.example.docket_medaf.Dto.DocketUpdateRequest;
import com.example.docket_medaf.Dto.PagedResponse;
import com.example.docket_medaf.Dto.PlannedTIME.PlannedTimelineDto;
import com.example.docket_medaf.Dto.PlannedTIME.StatusValidationDto;
import com.example.docket_medaf.Entity.Docket;
import com.example.docket_medaf.Entity.Historique;
import com.example.docket_medaf.Entity.Status;
import com.example.docket_medaf.Mapper.DocketMapper;
import com.example.docket_medaf.Repository.DocketRepository;
import com.example.docket_medaf.Repository.HistoriqueRepository;
import com.example.docket_medaf.Repository.StatusRepository;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class DocketServiceImpl implements DocketService {

    private final DocketRepository docketRepository;
    private final DocketMapper mapper;
    private final HistoriqueRepository historiqueRepository;
    private final StatusProgressionService statusProgressionService;
    private final StatusRepository statusRepository;

    @Override
    @Transactional(readOnly = true)
    public DataGridResponse query(DataGridRequest req) {
        return docketRepository.queryDockets(req);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<DocketDto> list(String q, int page, int size, String sort) {
        q = (q == null) ? "" : q.trim();
        Sort s = parseSort(sort);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 1000);
        Pageable pageable = PageRequest.of(safePage, safeSize, s);

        Page<Docket> result = docketRepository.search(q, pageable);
        return PagedResponse.of(result.map(mapper::toDto));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Docket> listForPage(String q, PageRequest pr) {
        q = (q == null) ? "" : q.trim();
        return docketRepository.search(q, pr);
    }

    @Override
    @Transactional(readOnly = true)
    public DocketDto get(Long id) {
        return mapper.toDto(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Docket getEntity(Long id) {
        return findOrThrow(id);
    }

    @Override
    public DocketDto create(DocketCreateRequest req) {
        Docket entity = mapper.fromCreate(req);
        return mapper.toDto(docketRepository.save(entity));
    }

    @Override
    public DocketDto update(Long id, DocketUpdateRequest req) {
        Docket e = docketRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Docket not found"));

        if (req.getDocketNumber() != null)
            e.setDocketNumber(req.getDocketNumber());
        if (req.getSender() != null)
            e.setSender(req.getSender());
        if (req.getReceiver() != null)
            e.setReceiver(req.getReceiver());
        if (req.getFromLocation() != null)
            e.setFromLocation(req.getFromLocation());
        if (req.getToLocation() != null)
            e.setToLocation(req.getToLocation());
        if (req.getFlight() != null)
            e.setFlight(req.getFlight());
        if (req.getCarrier() != null)
            e.setCarrier(req.getCarrier());
        if (req.getPackageCount() != null)
            e.setPackageCount(req.getPackageCount());
        if (req.getWeight() != null)
            e.setWeight(req.getWeight());
        if (req.getStatus() != null)
            e.setStatus(req.getStatus());

        Docket saved = docketRepository.save(e);
        return mapper.toDto(saved);
    }

    @Override
    public void delete(Long id) {
        docketRepository.deleteById(id);
    }

    @Override
    public void bulkDelete(Collection<Long> ids) {
        docketRepository.deleteAllByIdInBatch(ids);
    }

    @Override
    public void createFromEntity(Docket d) {
        docketRepository.save(d);
    }

    @Override
    public void updateFromEntity(Long id, Docket d) {
        Docket existing = findOrThrow(id);
        existing.setDocketNumber(d.getDocketNumber());
        existing.setSender(d.getSender());
        existing.setReceiver(d.getReceiver());
        existing.setFromLocation(d.getFromLocation());
        existing.setToLocation(d.getToLocation());
        existing.setWeight(d.getWeight());
        existing.setPackageCount(d.getPackageCount());
        existing.setStatus(d.getStatus());
        docketRepository.save(existing);
    }

    @Override
    @Transactional(readOnly = true)
    public List<?> findStatusByDocket(Long docketId) {
        return docketRepository.findStatusesByDocketId(docketId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<?> findDocsByDocketAndType(Long docketId, String type) {
        return docketRepository.findDocumentsByDocketIdAndType(docketId, type);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocketDto> export(String q) {
        q = (q == null) ? "" : q.trim();
        return docketRepository.search(q,
                PageRequest.of(0, 10_000, Sort.by("createdAt").descending()))
                .map(mapper::toDto)
                .getContent();
    }

    // ===== TIMELINE ET STATUS MANAGEMENT =====

    @Override
    @Transactional(readOnly = true)
    public PlannedTimelineDto generatePlannedTimeline(Long docketId, LocalDateTime ltaDate) {
        return statusProgressionService.generatePlannedTimeline(docketId, ltaDate);
    }

    @Override
    @Transactional
    public PlannedTimelineDto applyAutoStatusProgression(Long docketId, LocalDateTime ltaDate,
            boolean overwriteExisting) {
        PlannedTimelineDto result = statusProgressionService.applyAutoStatusProgression(docketId, ltaDate,
                overwriteExisting);

        Docket docket = findOrThrow(docketId);
        Historique historique = new Historique();
        historique.setDocket(docket);
        historique.setAction("Timeline automatique appliquée avec date LTA: " + ltaDate);
        historique.setDate(LocalDateTime.now());

        historiqueRepository.save(historique);
        return result;
    }

    @Override
    @Transactional
    public void validateStatus(Long docketId, StatusValidationDto validation) {
        statusProgressionService.validateStatus(docketId, validation);

        Docket docket = findOrThrow(docketId);
        Historique historique = new Historique();
        historique.setDocket(docket);
        historique.setAction("Status validé manuellement: " + validation.statusName() +
                " à " + validation.validatedAt());
        historique.setDate(LocalDateTime.now());

        historiqueRepository.save(historique);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Status> getStatusHistory(Long docketId) {
        return statusProgressionService.getStatusHistory(docketId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasAppliedTimeline(Long docketId) {
        return statusProgressionService.hasAppliedTimeline(docketId);
    }

    @Override
    @Transactional
    public PlannedTimelineDto applyAutoStatusProgressionAdvanced(Long docketId, LocalDateTime ltaDate,
            boolean overwriteExisting, boolean skipWeekends) {
        return applyAutoStatusProgression(docketId, ltaDate, overwriteExisting);
    }

    @Override
    @Transactional(readOnly = true)
    public PlannedTimelineDto previewTimelineAdjustment(Long docketId, LocalDateTime newLtaDate) {
        return generatePlannedTimeline(docketId, newLtaDate);
    }

    // ===== HELPER METHODS =====

    private Docket findOrThrow(Long id) {
        return docketRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Docket introuvable: " + id));
    }

    private Sort parseSort(String sort) {
        try {
            String[] parts = (sort == null ? "" : sort).split(",");
            String field = (parts.length > 0 && !parts[0].isBlank()) ? parts[0].trim() : "createdAt";
            String dir = (parts.length > 1 ? parts[1].trim() : "DESC");
            return "DESC".equalsIgnoreCase(dir)
                    ? Sort.by(field).descending()
                    : Sort.by(field).ascending();
        } catch (Exception e) {
            return Sort.by("createdAt").descending();
        }
    }

    // ===== STATISTIQUES =====

    public long countAll() {
        return docketRepository.count();
    }

    public long countByStatus(String status) {
        return docketRepository.countByStatus(status);
    }

    public Map<String, Long> getAllStats() {
        Map<String, Long> stats = new HashMap<>();
        stats.put("total", docketRepository.count());
        stats.put("shipped", docketRepository.countShippedDockets());
        stats.put("arrived", docketRepository.countArrivedDockets());
        stats.put("cleared", docketRepository.countClearedDockets());
        stats.put("delivered", docketRepository.countDeliveredDockets());
        stats.put("transfer", docketRepository.countTransferDockets());
        return stats;
    }

    // ===== NOUVEAUX MÉTHODES POUR FILTRAGE =====

    private DocketDto toDto(Docket docket) {
        return mapper.toDto(docket);
    }

    public PagedResponse<DocketDto> filterDockets(String status, String searchTerm,
            int page, int size, String sort) {

        Sort.Direction direction = sort.toLowerCase().contains("desc") ? Sort.Direction.DESC : Sort.Direction.ASC;
        String property = sort.split(",")[0];
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(direction, property));

        Page<Docket> docketsPage;

        boolean hasStatus = status != null && !status.trim().isEmpty();
        boolean hasSearchTerm = searchTerm != null && !searchTerm.trim().isEmpty();

        if (hasStatus && hasSearchTerm) {
            docketsPage = docketRepository.findByStatusAndSearchTerm(status, searchTerm, pageRequest);
        } else if (hasStatus) {
            docketsPage = docketRepository.findByStatusIgnoreCase(status, pageRequest);
        } else if (hasSearchTerm) {
            docketsPage = docketRepository.findBySearchTerm(searchTerm, pageRequest);
        } else {
            docketsPage = docketRepository.findAll(pageRequest);
        }

        List<DocketDto> dockets = docketsPage.getContent().stream()
                .map(this::toDto)
                .collect(Collectors.toList());

        return new PagedResponse<>(
                dockets,
                docketsPage.getNumber(),
                docketsPage.getSize(),
                docketsPage.getTotalElements(),
                docketsPage.getTotalPages());
    }

    public List<StatusFilterController.StatusCount> getStatusCounts() {
        List<Object[]> results = docketRepository.countByStatusGrouped();

        return results.stream()
                .map(row -> new StatusFilterController.StatusCount(
                        (String) row[0],
                        (Long) row[1]))
                .collect(Collectors.toList());
    }

    public List<DocketDto> quickSearch(String term, String status) {
        List<Docket> dockets;
        boolean hasStatus = status != null && !status.trim().isEmpty();

        if (hasStatus) {
            dockets = docketRepository.findByQuickSearchWithStatus(term, status);
        } else {
            dockets = docketRepository.findByQuickSearch(term);
        }

        return dockets.stream()
                .limit(10)
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public List<StatusInfoDto> getStatusesWithValidationInfo(Long docketId) {
        List<Status> statuses = statusRepository.findByDocketIdOrderByDateAsc(docketId);

        return statuses.stream()
                .map(status -> {
                    StatusInfoDto dto = new StatusInfoDto();
                    dto.setStatusName(status.getStatusName());
                    dto.setDate(status.getDate());
                    dto.setIsValidated(status.getValidatedByUser() != null);
                    dto.setValidatedBy(
                            status.getValidatedByUser() != null ? status.getValidatedByUser().getUsername() : null);
                    dto.setValidatedAt(status.getDate());
                    dto.setStatusType(determineStatusType(status.getStatusName()));
                    return dto;
                })
                .collect(Collectors.toList());
    }

    public PagedResponse<DocketDto> advancedFilter(String status, String searchTerm,
            LocalDateTime fromDate, LocalDateTime toDate,
            Double weightMin, Double weightMax,
            String fromLocation, String toLocation,
            String carrier, String validationFilter,
            int page, int size, String sort) {

        Sort.Direction direction = sort.toLowerCase().contains("desc") ? Sort.Direction.DESC : Sort.Direction.ASC;
        String property = sort.split(",")[0];
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(direction, property));

        Page<Docket> docketsPage = docketRepository.findWithAdvancedFilters(
                status, searchTerm, fromDate, toDate, pageRequest);

        List<DocketDto> dockets = docketsPage.getContent().stream()
                .map(this::toDto)
                .collect(Collectors.toList());

        return new PagedResponse<>(
                dockets,
                docketsPage.getNumber(),
                docketsPage.getSize(),
                docketsPage.getTotalElements(),
                docketsPage.getTotalPages());
    }

    public List<DocketDto> findDocketsWithValidatedStatuses() {
        List<Docket> dockets = docketRepository.findDocketsWithValidatedStatuses();
        return dockets.stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public Map<String, Object> getStatsByPeriod(LocalDateTime startDate, LocalDateTime endDate) {
        List<Object[]> results = docketRepository.getStatsByPeriod(startDate, endDate);

        Map<String, Object> stats = new HashMap<>();
        for (Object[] row : results) {
            String status = (String) row[0];
            Long count = (Long) row[1];
            Double avgWeight = (Double) row[2];
            Long totalPackages = (Long) row[3];

            Map<String, Object> statusStats = new HashMap<>();
            statusStats.put("count", count);
            statusStats.put("averageWeight", avgWeight);
            statusStats.put("totalPackages", totalPackages);

            stats.put(status, statusStats);
        }
        return stats;
    }

    private String determineStatusType(String statusName) {
        if ("Shipped".equals(statusName) || "Delivered".equals(statusName)) {
            return "MANUAL";
        }
        return "AUTO";
    }

    // ===== DTO =====
    public static class StatusInfoDto {
        private String statusName;
        private LocalDateTime date;
        private boolean isValidated;
        private String validatedBy;
        private LocalDateTime validatedAt;
        private String statusType;

        // Getters et setters
        public String getStatusName() {
            return statusName;
        }

        public void setStatusName(String statusName) {
            this.statusName = statusName;
        }

        public LocalDateTime getDate() {
            return date;
        }

        public void setDate(LocalDateTime date) {
            this.date = date;
        }

        public boolean isValidated() {
            return isValidated;
        }

        public void setIsValidated(boolean validated) {
            isValidated = validated;
        }

        public String getValidatedBy() {
            return validatedBy;
        }

        public void setValidatedBy(String validatedBy) {
            this.validatedBy = validatedBy;
        }

        public LocalDateTime getValidatedAt() {
            return validatedAt;
        }

        public void setValidatedAt(LocalDateTime validatedAt) {
            this.validatedAt = validatedAt;
        }

        public String getStatusType() {
            return statusType;
        }

        public void setStatusType(String statusType) {
            this.statusType = statusType;
        }
    }
}