package com.example.docket_medaf.Service.document;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.docket_medaf.Entity.Document;
import com.example.docket_medaf.Repository.DocumentRepository;

@Service
public class DocumentService {
    private final DocumentRepository documentRepository;

    public DocumentService(DocumentRepository documentRepository) {
        this.documentRepository = documentRepository;
    }

    public List<Document> getAll() {
        return documentRepository.findAll();
    }

    public Document getById(Long id) {
        return documentRepository.findById(id).orElse(null);
    }

    public Document create(Document doc) {
        return documentRepository.save(doc);
    }

    public Document update(Long id, Document updatedDoc) {
        return documentRepository.findById(id)
                .map(existing -> {
                    existing.setFileName(updatedDoc.getFileName());
                    existing.setFilePath(updatedDoc.getFilePath());
                    existing.setSha256(updatedDoc.getSha256());
                    existing.setSizeBytes(updatedDoc.getSizeBytes());
                    existing.setType(updatedDoc.getType());
                    existing.setWebViewLink(updatedDoc.getWebViewLink());
                    existing.setDocket(updatedDoc.getDocket());
                    return documentRepository.save(existing);
                })
                .orElse(null);
    }

    public void delete(Long id) {
        documentRepository.deleteById(id);
    }
}