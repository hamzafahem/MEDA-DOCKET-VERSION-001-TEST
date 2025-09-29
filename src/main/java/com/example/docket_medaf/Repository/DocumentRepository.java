package com.example.docket_medaf.Repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.docket_medaf.Entity.Document;

import java.util.Optional;

public interface DocumentRepository extends JpaRepository<Document, Long> {

    Optional<Document> findByFilePath(String filePath);

    Optional<Document> findBySha256(String sha256);

    Document findByDriveFileId(String driveFileId);
}
