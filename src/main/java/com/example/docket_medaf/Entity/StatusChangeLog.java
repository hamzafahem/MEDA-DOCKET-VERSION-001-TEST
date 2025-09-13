package com.example.docket_medaf.Entity;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Entity pour tracker TOUS les changements de statuts
 * Chaque modification est enregistrée avec détails complets
 */
@Entity
@Table(name = "status_change_logs")
@NoArgsConstructor
@AllArgsConstructor
@Data

@Builder
public class StatusChangeLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "docket_id", nullable = false)
    private Docket docket;

    // Nom du statut qui a changé
    private String statusName;

    // Ancienne date/heure (null si première fois)
    private LocalDateTime oldDateTime;

    // Nouvelle date/heure
    private LocalDateTime newDateTime;

    // Type de changement : MANUAL_INPUT, AUTO_CALCULATED, SYSTEM_UPDATE
    private String changeType;

    // Quand le changement a eu lieu
    private LocalDateTime changedAt;

    // Qui a fait le changement (null si système)
    private Long changedByUserId;

    // Différence en heures (pour analytics)
    private Long timeDifferenceHours;

    // Commentaire optionnel
    private String comment;

    // IP address pour audit trail
    private String ipAddress;

    // User agent pour tracking
    private String userAgent;

}
