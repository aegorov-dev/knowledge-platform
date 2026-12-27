package com.aegorov.knowledgeplatform.documentservice.controller;

import com.aegorov.knowledgeplatform.documentservice.application.service.TemporaryAccountService;
import com.aegorov.knowledgeplatform.documentservice.application.service.TemporaryAccountRateLimiter;
import com.aegorov.knowledgeplatform.documentservice.persistence.TemporaryAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.Clock;
import java.time.Instant;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final TemporaryAccountService temporaryAccountService;
    private final TemporaryAccountRateLimiter rateLimiter;
    private final TemporaryAccountRepository accounts;
    private final Clock clock;

    @PostMapping("/temporary")
    public ResponseEntity<?> createTemporaryAccount(
            @RequestHeader(value = "X-Real-IP", required = false) String realIp,
            jakarta.servlet.http.HttpServletRequest request) {
        String clientKey = (realIp == null || realIp.isBlank()) ? request.getRemoteAddr() : realIp;
        if (!rateLimiter.tryAcquire(clientKey)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(temporaryAccountService.create());
    }

    @GetMapping("/me")
    public AccountInfo me(Principal principal) {
        Instant expiresAt = accounts.findByUsernameAndExpiresAtAfter(principal.getName(), clock.instant())
                .map(account -> account.getExpiresAt())
                .orElseThrow();
        return new AccountInfo(principal.getName(), expiresAt);
    }

    public record AccountInfo(String username, Instant expiresAt) { }
}
