package com.example.docket_medaf.Repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.example.docket_medaf.Entity.StatusChangeLog;

@Repository
public interface StatusChangeLogRepository extends JpaRepository<StatusChangeLog, Long> {

    /**
     * Récupère tous les changements pour un docket, ordonnés par date de changement
     */
    List<StatusChangeLog> findByDocketIdOrderByChangedAtDesc(Long docketId);

    /**
     * Récupère les changements d'un statut spécifique pour un docket
     */
    List<StatusChangeLog> findByDocketIdAndStatusNameOrderByChangedAtDesc(Long docketId, String statusName);

    /**
     * Récupère les changements manuels seulement
     */
    List<StatusChangeLog> findByDocketIdAndChangeTypeOrderByChangedAtDesc(Long docketId, String changeType);

    /**
     * Compte les changements par type pour un docket
     */
    @Query("SELECT scl.changeType, COUNT(scl) FROM StatusChangeLog scl WHERE scl.docket.id = :docketId GROUP BY scl.changeType")
    List<Object[]> countChangesByType(@Param("docketId") Long docketId);

    /**
     * Récupère les changements dans une période donnée
     */
    List<StatusChangeLog> findByDocketIdAndChangedAtBetweenOrderByChangedAtDesc(
            Long docketId, LocalDateTime startDate, LocalDateTime endDate);

    /**
     * Récupère les changements faits par un utilisateur
     */
    List<StatusChangeLog> findByChangedByUserIdOrderByChangedAtDesc(Long userId);

    /**
     * Statistiques : nombre de modifications par statut
     */
    @Query("SELECT scl.statusName, COUNT(scl) FROM StatusChangeLog scl WHERE scl.docket.id = :docketId GROUP BY scl.statusName")
    List<Object[]> countChangesByStatus(@Param("docketId") Long docketId);

    /**
     * Trouve le dernier changement d'un statut pour un docket
     */
    StatusChangeLog findTopByDocketIdAndStatusNameOrderByChangedAtDesc(Long docketId, String statusName);

    /**
     * Vérifie si un statut a été modifié manuellement
     */
    boolean existsByDocketIdAndStatusNameAndChangeType(Long docketId, String statusName, String changeType);
}