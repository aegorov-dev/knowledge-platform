package com.aegorov.knowledgeplatform.documentservice.application.service;

import com.aegorov.knowledgeplatform.documentservice.persistence.TemporaryAccountEntity;
import com.aegorov.knowledgeplatform.documentservice.persistence.TemporaryAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class TemporaryAccountService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private final TemporaryAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Value("${knowledge-platform.demo-account.ttl:PT24H}")
    private Duration accountTtl;

    @Transactional
    public CreatedAccount create() {
        Instant now = clock.instant();
        for (int attempt = 0; attempt < 5; attempt++) {
            String username = "demo-" + randomToken(9).substring(0, 12);
            String password = randomToken(24);
            if (accounts.existsById(username)) {
                continue;
            }
            var account = accounts.save(new TemporaryAccountEntity(
                    username, passwordEncoder.encode(password), now, now.plus(accountTtl)));
            return new CreatedAccount(account.getUsername(), password, account.getExpiresAt());
        }
        throw new IllegalStateException("Could not allocate a temporary account");
    }

    private static String randomToken(int bytes) {
        byte[] token = new byte[bytes];
        RANDOM.nextBytes(token);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(token);
    }

    public record CreatedAccount(String username, String password, Instant expiresAt) { }
}
