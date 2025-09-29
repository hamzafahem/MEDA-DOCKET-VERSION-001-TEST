package com.example.docket_medaf.Entity;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonBackReference;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "historiques")
@NoArgsConstructor
@AllArgsConstructor
@Data

public class Historique {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String action; // création, modification, suppression, ajout statut...
    private LocalDateTime date;

    // Relations
    @ManyToOne
    @JoinColumn(name = "acteur_id")
    private User user;

    @ManyToOne
    @JoinColumn(name = "docket_id")
    @JsonBackReference("docket-historiques")
    private Docket docket;
}
