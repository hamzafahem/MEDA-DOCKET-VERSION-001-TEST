package com.example.docket_medaf.Repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.example.docket_medaf.Entity.Status;

@Repository
public interface StatusRepository extends JpaRepository<Status, Long> {

    /**
     * Trouve tous les statuts d'un docket ordonnés par date
     */
    List<Status> findByDocketIdOrderByDateAsc(Long docketId);

    /**
     * Trouve tous les statuts d'un docket ordonnés par date décroissante
     */
    List<Status> findByDocketIdOrderByDateDesc(Long docketId);

    /**
     * Trouve le dernier statut d'un docket
     */
    Optional<Status> findTopByDocketIdOrderByDateDesc(Long docketId);

    /**
     * Trouve un statut spécifique par nom pour un docket
     */
    Optional<Status> findByDocketIdAndStatusName(Long docketId, String statusName);

    /**
     * Compte le nombre de statuts pour un docket
     */
    long countByDocketId(Long docketId);

    /**
     * Supprime tous les statuts d'un docket
     */
    @Modifying
    @Query("DELETE FROM Status s WHERE s.docket.id = :docketId")
    void deleteByDocketId(@Param("docketId") Long docketId);

    /**
     * Vérifie si un statut existe pour un docket
     */
    boolean existsByDocketIdAndStatusName(Long docketId, String statusName);

    /**
     * Trouve tous les statuts validés par un utilisateur
     */
    List<Status> findByValidatedByUserId(Long userId);
}
