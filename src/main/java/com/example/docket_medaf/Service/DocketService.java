package com.example.docket_medaf.Service;

import com.example.docket_medaf.Dto.*;
import com.example.docket_medaf.Dto.PlannedTIME.PlannedTimelineDto;
import com.example.docket_medaf.Dto.PlannedTIME.StatusValidationDto;
import com.example.docket_medaf.Entity.Docket;
import com.example.docket_medaf.Entity.Status;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface DocketService {
    DataGridResponse query(DataGridRequest req);

    PagedResponse<DocketDto> list(String q, int page, int size, String sort);

    Page<Docket> listForPage(String q, PageRequest pr); // للـ Thymeleaf

    DocketDto get(Long id);

    Docket getEntity(Long id);

    DocketDto create(DocketCreateRequest req);

    DocketDto update(Long id, DocketUpdateRequest req);

    void delete(Long id);

    void bulkDelete(Collection<Long> ids);

    // Thymeleaf helpers
    void createFromEntity(Docket d);

    void updateFromEntity(Long id, Docket d);

    // Docs/Statuses helpers
    List<?> findStatusByDocket(Long docketId);

    List<?> findDocsByDocketAndType(Long docketId, String type);

    List<DocketDto> export(String q);
    //////////////////////////////////////////////////////////////////////////////////
    /// //////////////////////////////////////////////////////////////////////////////
    /// ////////////////HADI LA PARTIE status w timeline///////////////////////////
    //////////////////////////////////////////////////////////////////////////////////
    /// //////////////////////////////////////////////////////////////////////////
    // ... vos méthodes existantes ...

    /**
     * Génère un planning de timeline basé sur la date LTA sans l'enregistrer
     */
    PlannedTimelineDto generatePlannedTimeline(Long docketId, LocalDateTime ltaDate);

    /**
     * Applique automatiquement la progression des statuts
     */
    PlannedTimelineDto applyAutoStatusProgression(Long docketId, LocalDateTime ltaDate, boolean overwriteExisting);

    /**
     * Valide manuellement un statut à une date donnée
     */
    void validateStatus(Long docketId, StatusValidationDto validation);

    // Ajouts à votre interface DocketService.java :

    /**
     * Vérifie si un docket a déjà une timeline appliquée
     */
    boolean hasAppliedTimeline(Long docketId);

    /**
     * Récupère l'historique complet des statuts avec détails
     */
    List<Status> getStatusHistory(Long docketId);

    /**
     * Applique la timeline avec options avancées
     */
    PlannedTimelineDto applyAutoStatusProgressionAdvanced(Long docketId, LocalDateTime ltaDate,
            boolean overwriteExisting,
            boolean skipWeekends);

    /**
     * Prévisualise l'impact d'une nouvelle date LTA sur une timeline existante
     */
    PlannedTimelineDto previewTimelineAdjustment(Long docketId, LocalDateTime newLtaDate);

}
