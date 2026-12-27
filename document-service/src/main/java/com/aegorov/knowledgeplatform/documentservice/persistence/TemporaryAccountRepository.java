package com.aegorov.knowledgeplatform.documentservice.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface TemporaryAccountRepository extends JpaRepository<TemporaryAccountEntity, String> {

    List<TemporaryAccountEntity> findByExpiresAtBefore(Instant timestamp);

    java.util.Optional<TemporaryAccountEntity> findByUsernameAndExpiresAtAfter(String username, Instant timestamp);
}
