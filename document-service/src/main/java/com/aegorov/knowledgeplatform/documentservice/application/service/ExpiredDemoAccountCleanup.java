package com.aegorov.knowledgeplatform.documentservice.application.service;

import com.aegorov.knowledgeplatform.documentservice.application.port.FileStorage;
import com.aegorov.knowledgeplatform.documentservice.persistence.DocumentRepository;
import com.aegorov.knowledgeplatform.documentservice.persistence.TemporaryAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.Clock;

@Slf4j
@Component
@RequiredArgsConstructor
public class ExpiredDemoAccountCleanup {

    private final TemporaryAccountRepository accounts;
    private final DocumentRepository documents;
    private final FileStorage fileStorage;
    private final JdbcClient jdbcClient;
    private final Clock clock;

    @Value("${knowledge-platform.demo-account.cleanup-batch-size:100}")
    private int batchSize;

    @Scheduled(fixedDelayString = "${knowledge-platform.demo-account.cleanup-delay:PT15M}")
    @Transactional
    public void cleanupExpiredAccounts() {
        var expired = accounts.findByExpiresAtBefore(clock.instant()).stream().limit(batchSize).toList();
        for (var account : expired) {
            String username = account.getUsername();
            var ownedDocuments = documents.findByOwnerId(username);

            jdbcClient.sql("DELETE FROM indexing_service.indexed_documents WHERE owner_id = :owner")
                    .param("owner", username).update();
            jdbcClient.sql("DELETE FROM rag_service.rag_conversations WHERE user_id = :owner")
                    .param("owner", username).update();

            boolean filesDeleted = true;
            for (var document : ownedDocuments) {
                try {
                    fileStorage.delete(document.getStorageKey());
                } catch (IOException | RuntimeException ex) {
                    filesDeleted = false;
                    log.warn("Could not remove expired demo file for account {}", username, ex);
                }
            }
            if (!filesDeleted) {
                continue;
            }

            jdbcClient.sql("DELETE FROM outbox_events WHERE aggregate_id IN " +
                            "(SELECT id FROM documents WHERE owner_id = :owner)")
                    .param("owner", username).update();
            documents.deleteByOwnerId(username);
            accounts.delete(account);
            log.info("Removed expired demo account and its data: {}", username);
        }
    }
}
