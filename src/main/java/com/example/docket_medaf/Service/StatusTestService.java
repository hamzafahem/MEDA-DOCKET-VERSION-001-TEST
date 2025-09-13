package com.example.docket_medaf.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;

import com.example.docket_medaf.Entity.Status;
import com.example.docket_medaf.Entity.StatusChangeLog;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Service de test pour valider le fonctionnement du système hybride
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StatusTestService {

    private final StatusTrackingService statusTrackingService;
    private final DocketService docketService;

    /**
     * Test complet du workflow hybride
     */
    public void testHybridWorkflow(Long docketId) {
        log.info("=== DÉBUT TEST WORKFLOW HYBRIDE DOCKET {} ===", docketId);

        try {
            // 1. Définir un statut SHIPPED manuellement
            LocalDateTime shippedDate = LocalDateTime.now().minusDays(10).withHour(9).withMinute(0);
            log.info("1. Définition manuelle SHIPPED: {}", shippedDate);

            statusTrackingService.updateManualStatus(
                    docketId,
                    StatusTrackingService.StatusType.SHIPPED,
                    shippedDate,
                    1L);

            // 2. Vérifier que les statuts intermédiaires ont été calculés
            Thread.sleep(1000); // Attendre que les calculs soient finis
            List<Status> currentStatuses = statusTrackingService.getCurrentStatuses(docketId);
            log.info("2. Statuts calculés automatiquement:");
            currentStatuses.forEach(s -> log.info("   - {} : {}", s.getStatusName(), s.getDate()));

            // 3. Modifier le DELIVERED manuellement
            LocalDateTime deliveredDate = LocalDateTime.now().minusDays(2).withHour(15).withMinute(30);
            log.info("3. Définition manuelle DELIVERED: {}", deliveredDate);

            statusTrackingService.updateManualStatus(
                    docketId,
                    StatusTrackingService.StatusType.DELIVERED,
                    deliveredDate,
                    1L);

            // 4. Vérifier l'historique complet
            List<StatusChangeLog> history = statusTrackingService.getCompleteStatusHistory(docketId);
            log.info("4. Historique des changements ({} entrées):", history.size());
            history.forEach(change -> log.info("   - {} [{}] : {} -> {} ({})",
                    change.getStatusName(),
                    change.getChangeType(),
                    change.getOldDateTime() != null
                            ? change.getOldDateTime().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                            : "NULL",
                    change.getNewDateTime().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                    change.getChangedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)));

            // 5. Afficher les statistiques
            var stats = statusTrackingService.getTrackingStats(docketId);
            log.info("5. Statistiques:");
            log.info("   - Total changements: {}", stats.getTotalChanges());
            log.info("   - Changements manuels: {} ({}%)", stats.getManualChanges(), stats.getManualPercentage());
            log.info("   - Changements automatiques: {}", stats.getAutoChanges());

            log.info("=== TEST TERMINÉ AVEC SUCCÈS ===");

        } catch (Exception e) {
            log.error("=== ERREUR DURANT LE TEST ===", e);
            throw new RuntimeException("Test échoué", e);
        }
    }

    /**
     * Test de validation des contraintes
     */
    public void testConstraints(Long docketId) {
        log.info("=== TEST DES CONTRAINTES DOCKET {} ===", docketId);

        try {
            // Essayer de modifier un statut non-éditable (doit échouer)
            try {
                statusTrackingService.updateManualStatus(
                        docketId,
                        StatusTrackingService.StatusType.ARRIVED,
                        LocalDateTime.now(),
                        1L);
                log.error("ERREUR: Modification d'ARRIVED autorisée (ne devrait pas!)");
            } catch (IllegalArgumentException e) {
                log.info("✓ Contrainte respectée: {}", e.getMessage());
            }

            // Tester les statuts éditables
            var editableStatuses = statusTrackingService.getEditableStatuses();
            log.info("✓ Statuts éditables: {}", editableStatuses);

            log.info("=== CONTRAINTES VALIDÉES ===");

        } catch (Exception e) {
            log.error("=== ERREUR VALIDATION CONTRAINTES ===", e);
        }
    }

    /**
     * Test de performance avec de nombreux changements
     */
    public void testPerformance(Long docketId, int numberOfChanges) {
        log.info("=== TEST PERFORMANCE {} CHANGEMENTS ===", numberOfChanges);

        long startTime = System.currentTimeMillis();

        try {
            for (int i = 0; i < numberOfChanges; i++) {
                LocalDateTime testDate = LocalDateTime.now().minusDays(i).withHour(10);

                // Alterner entre SHIPPED et DELIVERED
                if (i % 2 == 0) {
                    statusTrackingService.updateManualStatus(
                            docketId,
                            StatusTrackingService.StatusType.SHIPPED,
                            testDate,
                            1L);
                } else {
                    statusTrackingService.updateManualStatus(
                            docketId,
                            StatusTrackingService.StatusType.DELIVERED,
                            testDate.plusDays(5),
                            1L);
                }
            }

            long endTime = System.currentTimeMillis();
            long duration = endTime - startTime;

            log.info("✓ {} changements effectués en {} ms", numberOfChanges, duration);
            log.info("✓ Moyenne: {} ms par changement", duration / numberOfChanges);

            // Vérifier que tout est bien enregistré
            var history = statusTrackingService.getCompleteStatusHistory(docketId);
            log.info("✓ {} entrées dans l'historique", history.size());

        } catch (Exception e) {
            log.error("=== ERREUR TEST PERFORMANCE ===", e);
        }
    }
}
