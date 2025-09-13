package com.example.docket_medaf.Repository;

import com.example.docket_medaf.Entity.Docket;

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
    Page<Docket> search(@Param("q") String q, Pageable pageable); // ✅ يستعمل Pageable ديال Spring Data

    @Query("SELECT s FROM Status s WHERE s.docket.id = :docketId ORDER BY s.date ASC")
    List<?> findStatusesByDocketId(@Param("docketId") Long docketId);

    @Query("SELECT doc FROM Document doc WHERE doc.docket.id = :docketId AND doc.type = :type")
    List<?> findDocumentsByDocketIdAndType(@Param("docketId") Long docketId, @Param("type") String type);

    // Ajout à DocketRepository.java :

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
}
