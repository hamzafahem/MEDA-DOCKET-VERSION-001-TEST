package com.example.docket_medaf.Service;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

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
    // ✅ Ajout du service de tracking des statuts
    private final StatusProgressionService statusProgressionService;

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

        // Créer une entrée d'historique pour l'application de la timeline
        Docket docket = findOrThrow(docketId);
        Historique historique = new Historique();
        historique.setDocket(docket);
        historique.setAction("Timeline automatique appliquée avec date LTA: " + ltaDate);
        historique.setDate(LocalDateTime.now());
        // historique.setUser(getCurrentUser()); // TODO: Selon votre système d'auth

        historiqueRepository.save(historique);

        return result;
    }

    @Override
    @Transactional
    public void validateStatus(Long docketId, StatusValidationDto validation) {
        statusProgressionService.validateStatus(docketId, validation);

        // Créer un historique spécifique pour la validation manuelle
        Docket docket = findOrThrow(docketId);
        Historique historique = new Historique();
        historique.setDocket(docket);
        historique.setAction("Status validé manuellement: " + validation.statusName() +
                " à " + validation.validatedAt());
        historique.setDate(LocalDateTime.now());
        // historique.setUser(getCurrentUser()); // TODO: Selon votre système d'auth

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
        // Pour l'instant, ignorer skipWeekends et utiliser la méthode standard
        return applyAutoStatusProgression(docketId, ltaDate, overwriteExisting);
    }

    @Override
    @Transactional(readOnly = true)
    public PlannedTimelineDto previewTimelineAdjustment(Long docketId, LocalDateTime newLtaDate) {
        // Générer une nouvelle timeline avec la nouvelle date pour prévisualisation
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
}