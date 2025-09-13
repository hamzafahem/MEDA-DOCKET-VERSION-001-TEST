package com.example.docket_medaf.Service;

import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.docket_medaf.Dto.PlannedTIME.PlannedTimelineDto;
import com.example.docket_medaf.Dto.PlannedTIME.StatusValidationDto;
import com.example.docket_medaf.Dto.PlannedTIME.TimelineItemDto;
import com.example.docket_medaf.Entity.Docket;
import com.example.docket_medaf.Entity.Historique;
import com.example.docket_medaf.Entity.Status;
import com.example.docket_medaf.Entity.User;
import com.example.docket_medaf.Repository.DocketRepository;
import com.example.docket_medaf.Repository.HistoriqueRepository;
import com.example.docket_medaf.Repository.userRepository;
import com.example.docket_medaf.Repository.StatusRepository;
import com.example.docket_medaf.Util.BusinessDayCalculator;
import com.example.docket_medaf.timeline.TimelinePlanner;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import lombok.RequiredArgsConstructor;

/**
 * Service spécialisé pour la gestion de la progression automatique des statuts
 */
@Service
@RequiredArgsConstructor
// @Slf4j
@Transactional
public class StatusProgressionService {
    private static final Logger log = LoggerFactory.getLogger(StatusProgressionService.class);
    private final DocketRepository docketRepository;
    private final StatusRepository statusRepository;
    private final HistoriqueRepository historiqueRepository;
    private final userRepository userRepository;

    /**
     * Génère une timeline planifiée sans l'enregistrer
     */
    @Transactional(readOnly = true)
    public PlannedTimelineDto generatePlannedTimeline(Long docketId, LocalDateTime ltaDate) {
        Docket docket = findDocketOrThrow(docketId);
        return TimelinePlanner.generateFromLtaDate(docket, ltaDate);
    }

    /**
     * Applique automatiquement la progression des statuts avec la nouvelle logique
     */
    @Transactional
    public PlannedTimelineDto applyAutoStatusProgression(Long docketId, LocalDateTime ltaDate,
            boolean overwriteExisting) {
        Docket docket = findDocketOrThrow(docketId);

        // Générer la timeline planifiée
        PlannedTimelineDto plannedTimeline = TimelinePlanner.generateFromLtaDate(docket, ltaDate);

        // Optionnellement supprimer l'historique existant
        if (overwriteExisting) {
            statusRepository.deleteByDocketId(docketId);
            historiqueRepository.deleteByDocketId(docketId);
            log.info("Historique existant supprimé pour docket {}", docketId);
        }

        // Obtenir un utilisateur système pour les actions automatiques
        User systemUser = getSystemUser();

        // Créer les statuts et historiques pour chaque étape
        for (TimelineItemDto item : plannedTimeline.items()) {
            LocalDateTime statusDateTime = BusinessDayCalculator.toLocalDateTime(item.plannedAt());

            // Créer le statut
            Status status = new Status();
            status.setStatusName(item.statusName());
            status.setDate(statusDateTime);
            status.setDocket(docket);
            status.setValidatedByUser(systemUser);
            statusRepository.save(status);

            // Créer l'historique correspondant
            Historique historique = new Historique();
            historique.setDocket(docket);
            historique.setUser(systemUser);
            historique.setAction(String.format("Status automatique appliqué: %s (Source: %s)",
                    item.statusName(),
                    item.source()));
            historique.setDate(statusDateTime);
            historiqueRepository.save(historique);

            log.info("Statut '{}' programmé pour {} (docket {})",
                    item.statusName(), statusDateTime, docketId);
        }

        // Mettre à jour le statut actuel du docket avec le premier statut (Shipped)
        if (!plannedTimeline.items().isEmpty()) {
            TimelineItemDto firstItem = plannedTimeline.items().get(0);
            docket.setStatus(firstItem.statusName());
            docketRepository.save(docket);

            log.info("Statut principal du docket {} mis à jour: {}",
                    docketId, firstItem.statusName());
        }

        return plannedTimeline;
    }

    /**
     * Valide manuellement un statut à une date donnée
     */
    @Transactional
    public void validateStatus(Long docketId, StatusValidationDto validation) {
        Docket docket = findDocketOrThrow(docketId);
        User currentUser = getCurrentUser();

        // Vérifier si ce statut existe déjà
        Optional<Status> existingStatus = statusRepository
                .findByDocketIdAndStatusName(docketId, validation.statusName());

        Status status;
        if (existingStatus.isPresent()) {
            // Mettre à jour le statut existant
            status = existingStatus.get();
            status.setDate(validation.validatedAt());
            status.setValidatedByUser(currentUser);
            log.info("Statut existant '{}' mis à jour pour docket {}",
                    validation.statusName(), docketId);
        } else {
            // Créer un nouveau statut
            status = new Status();
            status.setStatusName(validation.statusName());
            status.setDate(validation.validatedAt());
            status.setDocket(docket);
            status.setValidatedByUser(currentUser);
            log.info("Nouveau statut '{}' créé pour docket {}",
                    validation.statusName(), docketId);
        }

        statusRepository.save(status);

        // Créer une entrée d'historique pour la validation manuelle
        Historique historique = new Historique();
        historique.setDocket(docket);
        historique.setUser(currentUser);
        historique.setAction(String.format("Status validé manuellement: %s", validation.statusName()));
        historique.setDate(validation.validatedAt());
        historiqueRepository.save(historique);

        // Mettre à jour le statut principal si c'est le statut le plus récent
        updateDocketMainStatus(docket);
    }

    /**
     * Récupère l'historique des statuts d'un docket
     */
    @Transactional(readOnly = true)
    public List<Status> getStatusHistory(Long docketId) {
        return statusRepository.findByDocketIdOrderByDateAsc(docketId);
    }

    /**
     * Vérifie si un docket a déjà une timeline appliquée
     */
    @Transactional(readOnly = true)
    public boolean hasAppliedTimeline(Long docketId) {
        return statusRepository.countByDocketId(docketId) > 0;
    }

    /**
     * Met à jour le statut principal du docket basé sur le dernier statut
     */
    private void updateDocketMainStatus(Docket docket) {
        Optional<Status> latestStatus = statusRepository
                .findTopByDocketIdOrderByDateDesc(docket.getId());

        if (latestStatus.isPresent()) {
            docket.setStatus(latestStatus.get().getStatusName());
            docketRepository.save(docket);
            log.info("Statut principal du docket {} mis à jour: {}",
                    docket.getId(), latestStatus.get().getStatusName());
        }
    }

    /**
     * Obtient l'utilisateur système pour les actions automatiques
     */
    private User getSystemUser() {
        return userRepository.findByUsername("system")
                .orElseGet(() -> {
                    User systemUser = new User();
                    systemUser.setUsername("system");
                    systemUser.setPassword("N/A");
                    systemUser.setRole("SYSTEM");
                    systemUser.setEmail("system@medaf.local");
                    systemUser.setCreatedAt(LocalDateTime.now());
                    return userRepository.save(systemUser);
                });

    }

    /**
     * Obtient l'utilisateur actuel (à implémenter selon votre système d'auth)
     */
    private User getCurrentUser() {
        // TODO: Implémenter selon votre système d'authentification
        // Pour l'instant, retourner l'utilisateur système
        return getSystemUser();
    }

    /**
     * Trouve un docket ou lance une exception
     */
    private Docket findDocketOrThrow(Long id) {
        return docketRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Docket introuvable: " + id));
    }
}
