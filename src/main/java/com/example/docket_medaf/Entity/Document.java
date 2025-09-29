package com.example.docket_medaf.Entity;

import java.time.Instant;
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
@Table(name = "documents")
@NoArgsConstructor
@AllArgsConstructor
@Data
public class Document {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String fileName;
    private String filePath; // المسار المحلي
    private String type; // LTA | POD
    private Instant uploadedAt;

    // روابط Google Drive
    private String driveFileId;
    private String webViewLink;

    // معلومات للنزاهة وتفادي الدوبليكات
    private String sha256;
    private Long sizeBytes;
    private Instant localModifiedAt;

    // Relations
    @ManyToOne
    @JoinColumn(name = "docket_id")
    @JsonBackReference("docket-documents")
    private Docket docket;

}
