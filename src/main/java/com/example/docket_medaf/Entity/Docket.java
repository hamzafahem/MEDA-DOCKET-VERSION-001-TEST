package com.example.docket_medaf.Entity;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "dockets")
@NoArgsConstructor
@AllArgsConstructor
@Data
public class Docket {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String docketNumber;

    private String sender;
    @Column(name = "received", columnDefinition = "text")
    private String receiver;
    private String fromLocation;
    private String toLocation;
    private String flight;
    private String carrier;

    private Integer packageCount;
    private Double weight;

    private String status; // shipped, delivered…

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "docket", cascade = CascadeType.ALL)
    // @JsonManagedReference // Déjà présent - OK
    @JsonManagedReference("docket-statuses")
    private List<Status> statusHistory;

    @OneToMany(mappedBy = "docket", cascade = CascadeType.ALL)
    // @JsonManagedReference
    @JsonManagedReference("docket-documents")
    private List<Document> documents;

    @OneToMany(mappedBy = "docket", cascade = CascadeType.ALL)
    // @JsonManagedReference
    @JsonManagedReference("docket-historiques")
    private List<Historique> historiques;

    public void setPackageCount(Integer v) {
        this.packageCount = v;
    }

    public void setWeight(Double v) {
        this.weight = v;
    }

}
