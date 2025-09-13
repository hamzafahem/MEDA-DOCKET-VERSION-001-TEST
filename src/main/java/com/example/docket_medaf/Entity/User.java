package com.example.docket_medaf.Entity;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "users")
@NoArgsConstructor
@AllArgsConstructor
@Data

@Builder
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String password; // hashé

    @Column(nullable = false)
    private String role; // USER / ADMIN

    private String email;
    private LocalDateTime createdAt;
    private LocalDateTime lastLogin;

    // Relations
    @OneToMany(mappedBy = "validatedByUser", cascade = CascadeType.ALL)
    private List<Status> statuses;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL)
    private List<Historique> historiques;

}
