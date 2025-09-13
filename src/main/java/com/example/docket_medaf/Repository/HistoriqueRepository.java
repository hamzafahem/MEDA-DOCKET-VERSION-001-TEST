package com.example.docket_medaf.Repository;

import org.springframework.stereotype.Repository;
import com.example.docket_medaf.Entity.Historique;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository pour la gestion de l'historique des dockets
 */
@Repository
public interface HistoriqueRepository extends JpaRepository<Historique, Long> {
    /**
     * Trouve l'historique d'un docket ordonné par date croissante
     */
    List<Historique> findByDocketIdOrderByDateAsc(Long docketId);

    /**
     * Trouve l'historique d'un docket ordonné par date décroissante
     */
    List<Historique> findByDocketIdOrderByDateDesc(Long docketId);

    /**
     * Supprime tout l'historique d'un docket (pour les overwrite)
     */
    @Transactional
    void deleteByDocketId(Long docketId);

    /**
     * Trouve les historiques contenant une action spécifique
     */
    List<Historique> findByActionContainingIgnoreCase(String action);

    /**
     * Trouve les historiques d'un docket pour une période donnée
     */
    List<Historique> findByDocketIdAndDateBetween(Long docketId, LocalDateTime start, LocalDateTime end);

    /**
     * Compte le nombre d'historiques pour un docket
     */
    long countByDocketId(Long docketId);

    /**
     * Trouve le dernier historique d'un docket
     */
    @Query("SELECT h FROM Historique h WHERE h.docket.id = :docketId ORDER BY h.date DESC LIMIT 1")
    Historique findLatestByDocketId(@Param("docketId") Long docketId);

    /**
     * Trouve les historiques récents (dernières 24h) pour un docket
     */
    @Query("SELECT h FROM Historique h WHERE h.docket.id = :docketId AND h.date >= :since ORDER BY h.date DESC")
    List<Historique> findRecentByDocketId(@Param("docketId") Long docketId, @Param("since") LocalDateTime since);

    /**
     * Trouve tous les historiques contenant un statut spécifique
     */
    @Query("SELECT h FROM Historique h WHERE h.action LIKE %:status% ORDER BY h.date DESC")
    List<Historique> findByStatusName(@Param("status") String status);
}