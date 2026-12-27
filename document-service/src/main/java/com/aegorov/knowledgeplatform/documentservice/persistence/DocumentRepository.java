package com.aegorov.knowledgeplatform.documentservice.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DocumentRepository extends JpaRepository<DocumentEntity, UUID> {

    Optional<DocumentEntity> findByOwnerIdAndFileName(String ownerId, String fileName);

    java.util.List<DocumentEntity> findByOwnerId(String ownerId);

    void deleteByOwnerId(String ownerId);
}
