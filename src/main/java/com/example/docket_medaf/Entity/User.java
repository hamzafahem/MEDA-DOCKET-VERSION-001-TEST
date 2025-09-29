package com.example.docket_medaf.Entity;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "users")
@NoArgsConstructor
@AllArgsConstructor
@Data
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String password; // hashé

    @Column(nullable = false)
    @JsonIgnore
    private String role; // USER / ADMIN

    private String email;
    private LocalDateTime createdAt;
    private LocalDateTime lastLogin;

    // Relations
    @OneToMany(mappedBy = "validatedByUser", cascade = CascadeType.ALL)
    @JsonIgnore // Zid hada bach ma ykhdmush f serialization
    private List<Status> statuses;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL)
    @JsonIgnore // W hada kameen
    private List<Historique> historiques;

}
