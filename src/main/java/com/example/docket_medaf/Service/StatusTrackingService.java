package com.example.docket_medaf.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.example.docket_medaf.Entity.Docket;
import com.example.docket_medaf.Entity.Status;
import com.example.docket_medaf.Entity.StatusChangeLog;
import com.example.docket_medaf.Repository.DocketRepository;
import com.example.docket_medaf.Repository.StatusChangeLogRepository;
import com.example.docket_medaf.Repository.StatusRepository;
import com.example.docket_medaf.Util.BusinessDayCalculator;
import com.example.docket_medaf.timeline.TimelinePlanner;

import org.springframework.transaction.annotation.Transactional; // ✅ à utiliser

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Service de tracking complet des changements de statuts
 * Gère les inputs manuels (Shipped/Delivered) et auto-génération (autres)
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class StatusTrackingService {

    private final DocketRepository docketRepository;
    private final StatusRepository statusRepository;
    private final StatusChangeLogRepository statusChangeLogRepository;

    public enum StatusType {
        SHIPPED("Shipped", true), // User peut modifier
        ARRIVED("Arrived to final destination", false), // Auto seulement
        TRANSFER("Transfer To WH", false), // Auto seulement
        CLEARED("Cleared", false), // Auto seulement
        DELIVERED("Delivered", true); // User peut modifier

        private final String displayName;
        private final boolean userEditable;

        StatusType(String displayName, boolean userEditable) {
            this.displayName = displayName;
            this.userEditable = userEditable;
        }

        public String getDisplayName() {
            return displayName;
        }

        public boolean isUserEditable() {
            return userEditable;
        }
    }

    /**
     * Met à jour un statut manuellement (SHIPPED ou DELIVERED seulement)
     */
    public void updateManualStatus(Long docketId, StatusType statusType,
            LocalDateTime dateTime, Long userId) {

        if (!statusType.isUserEditable()) {
            throw new IllegalArgumentException("Le statut '" + statusType.getDisplayName() +
                    "' ne peut pas être modifié manuellement");
        }

        Docket docket = findDocketOrThrow(docketId);

        // Log le changement AVANT de faire la mise à jour
        logStatusChange(docket, statusType, dateTime, "MANUAL_INPUT", userId);

        // Sauvegarder/Mettre à jour le statut
        saveOrUpdateStatus(docket, statusType, dateTime, userId);

        // Si c'est SHIPPED, recalculer tous les statuts intermédiaires
        if (statusType == StatusType.SHIPPED) {
            recalculateIntermediateStatuses(docket, dateTime);
        }

        // Mettre à jour le statut principal du docket
        updateDocketMainStatus(docket);

        log.info("Statut {} mis à jour manuellement pour docket {} à {}",
                statusType.getDisplayName(), docketId, dateTime);
    }

    /**
     * Recalcule automatiquement les statuts intermédiaires basés sur SHIPPED
     */
    private void recalculateIntermediateStatuses(Docket docket, LocalDateTime shippedDate) {

        // Générer la timeline complète
        var timeline = TimelinePlanner.generateFromLtaDate(docket, shippedDate);

        // Pour chaque statut auto (ARRIVED, TRANSFER, CLEARED)
        for (var item : timeline.items()) {
            StatusType statusType = findStatusTypeByName(item.statusName());

            if (statusType != null && !statusType.isUserEditable()) {
                LocalDateTime calculatedDate = BusinessDayCalculator.toLocalDateTime(item.plannedAt());

                // Log le changement auto
                logStatusChange(docket, statusType, calculatedDate, "AUTO_CALCULATED", null);

                // Sauvegarder
                saveOrUpdateStatus(docket, statusType, calculatedDate, null);

                log.info("Statut {} calculé automatiquement pour docket {} à {}",
                        statusType.getDisplayName(), docket.getId(), calculatedDate);
            }
        }
    }

    /**
     * Sauvegarde ou met à jour un statut
     */
    private void saveOrUpdateStatus(Docket docket, StatusType statusType,
            LocalDateTime dateTime, Long userId) {

        Optional<Status> existingStatus = statusRepository
                .findByDocketIdAndStatusName(docket.getId(), statusType.getDisplayName());

        Status status;
        if (existingStatus.isPresent()) {
            status = existingStatus.get();
            status.setDate(dateTime);
        } else {
            status = new Status();
            status.setDocket(docket);
            status.setStatusName(statusType.getDisplayName());
            status.setDate(dateTime);
        }

        if (userId != null) {
            // TODO: Récupérer l'utilisateur depuis userId
            // status.setValidatedByUser(userService.findById(userId));
        }

        statusRepository.save(status);
    }

    /**
     * Enregistre chaque changement de statut dans le log
     */
    private void logStatusChange(Docket docket, StatusType statusType,
            LocalDateTime newDateTime, String changeType, Long userId) {

        // Récupérer l'ancien statut s'il existe
        Optional<Status> oldStatus = statusRepository
                .findByDocketIdAndStatusName(docket.getId(), statusType.getDisplayName());

        LocalDateTime oldDateTime = oldStatus.map(Status::getDate).orElse(null);

        // Créer le log de changement
        StatusChangeLog changeLog = new StatusChangeLog();
        changeLog.setDocket(docket);
        changeLog.setStatusName(statusType.getDisplayName());
        changeLog.setOldDateTime(oldDateTime);
        changeLog.setNewDateTime(newDateTime);
        changeLog.setChangeType(changeType); // MANUAL_INPUT, AUTO_CALCULATED, SYSTEM_UPDATE
        changeLog.setChangedAt(LocalDateTime.now());
        changeLog.setChangedByUserId(userId);

        // Calculer la différence si ancien statut existe
        if (oldDateTime != null) {
            long hoursDiff = java.time.Duration.between(oldDateTime, newDateTime).toHours();
            changeLog.setTimeDifferenceHours(hoursDiff);
        }

        statusChangeLogRepository.save(changeLog);

        log.debug("Changement de statut logged: {} - {} -> {} ({})",
                statusType.getDisplayName(), oldDateTime, newDateTime, changeType);
    }

    /**
     * Récupère l'historique complet des changements pour un docket
     */
    @Transactional(readOnly = true)
    public List<StatusChangeLog> getCompleteStatusHistory(Long docketId) {
        return statusChangeLogRepository.findByDocketIdOrderByChangedAtDesc(docketId);
    }

    /**
     * Récupère les statuts actuels d'un docket
     */
    @Transactional(readOnly = true)
    public List<Status> getCurrentStatuses(Long docketId) {
        return statusRepository.findByDocketIdOrderByDateAsc(docketId);
    }

    /**
     * Vérifie quels statuts peuvent être modifiés par l'utilisateur
     */
    @Transactional(readOnly = true)
    public List<StatusType> getEditableStatuses() {
        return List.of(StatusType.values()).stream()
                .filter(StatusType::isUserEditable)
                .collect(Collectors.toList());
    }

    /**
     * Statistiques des changements pour un docket
     */
    @Transactional(readOnly = true)
    public StatusTrackingStats getTrackingStats(Long docketId) {
        List<StatusChangeLog> changes = getCompleteStatusHistory(docketId);

        long manualChanges = changes.stream()
                .filter(c -> "MANUAL_INPUT".equals(c.getChangeType()))
                .count();

        long autoChanges = changes.stream()
                .filter(c -> "AUTO_CALCULATED".equals(c.getChangeType()))
                .count();

        return new StatusTrackingStats(docketId, changes.size(), manualChanges, autoChanges);
    }

    // Helper methods
    private StatusType findStatusTypeByName(String statusName) {
        for (StatusType type : StatusType.values()) {
            if (type.getDisplayName().equals(statusName)) {
                return type;
            }
        }
        return null;
    }

    private void updateDocketMainStatus(Docket docket) {
        Optional<Status> latestStatus = statusRepository
                .findTopByDocketIdOrderByDateDesc(docket.getId());

        if (latestStatus.isPresent()) {
            docket.setStatus(latestStatus.get().getStatusName());
            docketRepository.save(docket);
        }
    }

    private Docket findDocketOrThrow(Long id) {
        return docketRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Docket introuvable: " + id));
    }

    // Classe pour les statistiques
    public static class StatusTrackingStats {
        private final Long docketId;
        private final long totalChanges;
        private final long manualChanges;
        private final long autoChanges;

        public StatusTrackingStats(Long docketId, long totalChanges, long manualChanges, long autoChanges) {
            this.docketId = docketId;
            this.totalChanges = totalChanges;
            this.manualChanges = manualChanges;
            this.autoChanges = autoChanges;
        }

        // Getters
        public Long getDocketId() {
            return docketId;
        }

        public long getTotalChanges() {
            return totalChanges;
        }

        public long getManualChanges() {
            return manualChanges;
        }

        public long getAutoChanges() {
            return autoChanges;
        }

        public double getManualPercentage() {
            return totalChanges > 0 ? (manualChanges * 100.0) / totalChanges : 0;
        }
    }
}
