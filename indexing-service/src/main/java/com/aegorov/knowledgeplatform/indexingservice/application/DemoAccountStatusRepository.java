package com.aegorov.knowledgeplatform.indexingservice.application;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Repository
@RequiredArgsConstructor
public class DemoAccountStatusRepository {

    private final JdbcClient jdbcClient;

    public boolean isActive(String username, Instant now) {
        return jdbcClient.sql("""
                        SELECT 1 FROM public.demo_accounts
                        WHERE username = :username AND expires_at > :now
                        """)
                .param("username", username)
                .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .query(Integer.class)
                .optional()
                .isPresent();
    }
}
