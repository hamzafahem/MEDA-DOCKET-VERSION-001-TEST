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
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "statuses")
@NoArgsConstructor
@AllArgsConstructor
@Data

@Builder
public class Status {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String statusName; // Shipped, Arrived, Delivered
    private LocalDateTime date;

    @ManyToOne
    @JoinColumn(name = "validated_by")
    private User validatedByUser;

    @ManyToOne
    @JoinColumn(name = "docket_id")
    // @JsonBackReference // AJOUTEZ CECI
    @JsonBackReference("docket-statuses")
    private Docket docket;
}
