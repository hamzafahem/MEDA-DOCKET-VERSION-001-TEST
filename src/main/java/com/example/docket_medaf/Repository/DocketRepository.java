package com.example.docket_medaf.Repository;

import com.example.docket_medaf.Entity.Docket;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable; // ✅ الصحيح
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface DocketRepository extends JpaRepository<Docket, Long>, DocketQueryRepository {

        @Query("""
                            SELECT d FROM Docket d
                            WHERE (:q = ''
                               OR lower(d.docketNumber) LIKE lower(concat('%', :q, '%'))
                               OR lower(d.sender)       LIKE lower(concat('%', :q, '%'))
                               OR lower(d.receiver)     LIKE lower(concat('%', :q, '%'))
                               OR lower(d.fromLocation) LIKE lower(concat('%', :q, '%'))
                               OR lower(d.toLocation)   LIKE lower(concat('%', :q, '%')))
                        """)
        Page<Docket> search(@Param("q") String q, Pageable pageable);

        @Query("SELECT s FROM Status s WHERE s.docket.id = :docketId ORDER BY s.date ASC")
        List<?> findStatusesByDocketId(@Param("docketId") Long docketId);

        @Query("SELECT doc FROM Document doc WHERE doc.docket.id = :docketId AND doc.type = :type")
        List<?> findDocumentsByDocketIdAndType(@Param("docketId") Long docketId, @Param("type") String type);

        /**
         * Trouve un docket par son numéro
         */
        Optional<Docket> findByDocketNumber(String docketNumber);

        /**
         * Vérifie si un docket existe par son numéro
         */
        boolean existsByDocketNumber(String docketNumber);

        /**
         * Trouve tous les dockets avec leurs statuts
         */
        @Query("SELECT d FROM Docket d LEFT JOIN FETCH d.statusHistory WHERE d.docketNumber = :docketNumber")
        Optional<Docket> findByDocketNumberWithStatuses(@Param("docketNumber") String docketNumber);

        // Nouvelles méthodes pour les statistiques
        long countByStatus(String status);

        @Query("SELECT COUNT(d) FROM Docket d WHERE d.status = 'Shipped'")
        long countShippedDockets();

        @Query("SELECT COUNT(d) FROM Docket d WHERE d.status = 'Arrived to final destination'")
        long countArrivedDockets();

        @Query("SELECT COUNT(d) FROM Docket d WHERE d.status = 'Cleared'")
        long countClearedDockets();

        @Query("SELECT COUNT(d) FROM Docket d WHERE d.status = 'Delivered'")
        long countDeliveredDockets();

        @Query("SELECT COUNT(d) FROM Docket d WHERE d.status = 'Transfer To WH'")
        long countTransferDockets();

        ////////////////////////////////////////////////////////////////////////
        /// ////////////////////////////////////////////////////////////////////
        /// /
        /// /
        /// /HADCHI LI ZEDT F BARE DE RECHERCH DYAL TABLE
        /// ////////////////////////////////////////////////////////////////////
        /// ////////////////////////////////////////////////////////////////////

        /**
         * Filtrage par statut uniquement
         */
        Page<Docket> findByStatusIgnoreCase(String status, Pageable pageable);

        /**
         * Filtrage par statut ET terme de recherche
         */
        @Query("SELECT d FROM Docket d WHERE " +
                        "UPPER(d.status) = UPPER(:status) AND (" +
                        "UPPER(d.docketNumber) LIKE UPPER(CONCAT('%', :searchTerm, '%')) OR " +
                        "UPPER(d.sender) LIKE UPPER(CONCAT('%', :searchTerm, '%')) OR " +
                        "UPPER(d.receiver) LIKE UPPER(CONCAT('%', :searchTerm, '%')) OR " +
                        "UPPER(d.fromLocation) LIKE UPPER(CONCAT('%', :searchTerm, '%')) OR " +
                        "UPPER(d.toLocation) LIKE UPPER(CONCAT('%', :searchTerm, '%')))")
        Page<Docket> findByStatusAndSearchTerm(@Param("status") String status,
                        @Param("searchTerm") String searchTerm,
                        Pageable pageable);

        /**
         * Recherche par terme uniquement
         */
        @Query("SELECT d FROM Docket d WHERE " +
                        "UPPER(d.docketNumber) LIKE UPPER(CONCAT('%', :searchTerm, '%')) OR " +
                        "UPPER(d.sender) LIKE UPPER(CONCAT('%', :searchTerm, '%')) OR " +
                        "UPPER(d.receiver) LIKE UPPER(CONCAT('%', :searchTerm, '%')) OR " +
                        "UPPER(d.fromLocation) LIKE UPPER(CONCAT('%', :searchTerm, '%')) OR " +
                        "UPPER(d.toLocation) LIKE UPPER(CONCAT('%', :searchTerm, '%'))")
        Page<Docket> findBySearchTerm(@Param("searchTerm") String searchTerm, Pageable pageable);

        /**
         * Comptage des dockets par statut
         */
        @Query("SELECT d.status, COUNT(d) FROM Docket d GROUP BY d.status ORDER BY COUNT(d) DESC")
        List<Object[]> countByStatus();

        /**
         * Recherche rapide sans statut (top 10)
         */
        @Query("SELECT d FROM Docket d WHERE " +
                        "UPPER(d.docketNumber) LIKE UPPER(CONCAT('%', :term, '%')) OR " +
                        "UPPER(d.sender) LIKE UPPER(CONCAT('%', :term, '%')) OR " +
                        "UPPER(d.receiver) LIKE UPPER(CONCAT('%', :term, '%')) " +
                        "ORDER BY d.createdAt DESC")
        List<Docket> findByQuickSearch(@Param("term") String term);

        /**
         * Recherche rapide avec statut (top 10)
         */
        @Query("SELECT d FROM Docket d WHERE " +
                        "UPPER(d.status) = UPPER(:status) AND (" +
                        "UPPER(d.docketNumber) LIKE UPPER(CONCAT('%', :term, '%')) OR " +
                        "UPPER(d.sender) LIKE UPPER(CONCAT('%', :term, '%')) OR " +
                        "UPPER(d.receiver) LIKE UPPER(CONCAT('%', :term, '%'))) " +
                        "ORDER BY d.createdAt DESC")
        List<Docket> findByQuickSearchWithStatus(@Param("term") String term,
                        @Param("status") String status);

        /**
         * Trouver les dockets avec statuts validés
         */
        @Query("SELECT DISTINCT d FROM Docket d " +
                        "JOIN d.statusHistory s " +
                        "WHERE s.validatedByUser IS NOT NULL " +
                        "ORDER BY d.updatedAt DESC")
        List<Docket> findDocketsWithValidatedStatuses();

        /**
         * Trouver les dockets par statut avec information de validation
         */
        @Query("SELECT d FROM Docket d " +
                        "LEFT JOIN d.statusHistory s " +
                        "WHERE d.status = :status " +
                        "ORDER BY CASE WHEN s.validatedByUser IS NOT NULL THEN 1 ELSE 0 END DESC, d.updatedAt DESC")
        Page<Docket> findByStatusWithValidationInfo(@Param("status") String status, Pageable pageable);

        /**
         * Recherche avancée avec critères multiples
         */
        @Query("SELECT d FROM Docket d WHERE " +
                        "(:status IS NULL OR UPPER(d.status) = UPPER(:status)) AND " +
                        "(:searchTerm IS NULL OR :searchTerm = '' OR " +
                        " UPPER(d.docketNumber) LIKE UPPER(CONCAT('%', :searchTerm, '%')) OR " +
                        " UPPER(d.sender) LIKE UPPER(CONCAT('%', :searchTerm, '%')) OR " +
                        " UPPER(d.receiver) LIKE UPPER(CONCAT('%', :searchTerm, '%'))) AND " +
                        "(:fromDate IS NULL OR d.createdAt >= :fromDate) AND " +
                        "(:toDate IS NULL OR d.createdAt <= :toDate)")
        Page<Docket> findWithAdvancedFilters(@Param("status") String status,
                        @Param("searchTerm") String searchTerm,
                        @Param("fromDate") LocalDateTime fromDate,
                        @Param("toDate") LocalDateTime toDate,
                        Pageable pageable);

        /**
         * Statistiques par période
         */
        @Query("SELECT d.status, COUNT(d), AVG(d.weight), SUM(d.packageCount) " +
                        "FROM Docket d WHERE d.createdAt BETWEEN :startDate AND :endDate " +
                        "GROUP BY d.status")
        List<Object[]> getStatsByPeriod(@Param("startDate") LocalDateTime startDate,
                        @Param("endDate") LocalDateTime endDate);

        @Query("SELECT d.status, COUNT(d) FROM Docket d GROUP BY d.status ORDER BY COUNT(d) DESC")
        List<Object[]> countByStatusGrouped();

        ////////////////////////////////////////////////////////////////////////
        /// ////////////////////////////////////////////////////////////////////
        /// /
        /// /
        /// /HADCHI LI Bdet kanzed bach nder export data o nchofha mgada
        /// ////////////////////////////////////////////////////////////////////
        /// ////////////////////////////////////////////////////////////////////
        ///
        // جِب جميع الدوكيت مع الهيستوري ديال الstatus فمرة وحدة (تجنّب N+1)
        @Query("select distinct d from Docket d left join fetch d.statusHistory")
        List<Docket> findAllWithStatuses();

        // اختيارية: إلى بغيت تصفي بالإنشاء فـ DB
        @Query("select distinct d from Docket d left join fetch d.statusHistory " +
                        "where (:from is null or d.createdAt >= :from) and (:to is null or d.createdAt < :to)")
        List<Docket> findAllWithStatusesCreatedBetween(LocalDateTime from, LocalDateTime to);

        /**
         * Trouver tous les dockets par sender
         */
        List<Docket> findBySenderContainingIgnoreCase(String sender);

        /**
         * Trouver tous les dockets par carrier
         */
        List<Docket> findByCarrier(String carrier);

        /**
         * Trouver tous les dockets par statut
         */
        List<Docket> findByStatus(String status);

        /**
         * Trouver les dockets créés dans une période donnée
         */
        List<Docket> findByCreatedAtBetween(LocalDateTime start, LocalDateTime end);

        /**
         * Trouver les dockets mis à jour récemment (utile pour voir les imports
         * récents)
         */
        List<Docket> findByUpdatedAtAfter(LocalDateTime dateTime);

        /**
         * Query personnalisée pour trouver les dockets avec des statuts spécifiques
         */
        @Query("SELECT d FROM Docket d JOIN d.statusHistory s WHERE s.statusName = :statusName")
        List<Docket> findByStatusName(@Param("statusName") String statusName);

        /**
         * Trouver les dockets qui ont été importés aujourd'hui
         */
        @Query("SELECT d FROM Docket d WHERE d.createdAt >= :start AND d.createdAt < :end")
        List<Docket> findTodayImportedDockets(@Param("start") LocalDateTime start,
                        @Param("end") LocalDateTime end);

        /**
         * Trouver les dockets avec des données incomplètes (pour nettoyage)
         */
        @Query("SELECT d FROM Docket d WHERE d.sender IS NULL OR d.flight IS NULL OR d.carrier IS NULL")
        List<Docket> findIncompleteData();

        // Add this to your DocketRepository interface
        List<Docket> findByDocketNumberIn(List<String> docketNumbers);
}
