package com.aegorov.knowledgeplatform.documentservice.application.service;

import com.aegorov.knowledgeplatform.documentservice.persistence.TemporaryAccountEntity;
import com.aegorov.knowledgeplatform.documentservice.persistence.TemporaryAccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TemporaryAccountServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-27T05:00:00Z");

    @Mock
    private TemporaryAccountRepository accounts;

    @Test
    void createsRandomAccountWithHashedPasswordAndConfiguredExpiry() {
        var encoder = new BCryptPasswordEncoder();
        var service = new TemporaryAccountService(accounts, encoder,
                Clock.fixed(NOW, ZoneOffset.UTC));
        ReflectionTestUtils.setField(service, "accountTtl", Duration.ofHours(24));
        when(accounts.existsById(anyString())).thenReturn(false);
        when(accounts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var created = service.create();

        ArgumentCaptor<TemporaryAccountEntity> saved = ArgumentCaptor.forClass(TemporaryAccountEntity.class);
        verify(accounts).save(saved.capture());
        var persisted = saved.getValue();
        assertThat(created.username()).matches("demo-[A-Za-z0-9_-]{12}");
        assertThat(created.password()).isNotBlank();
        assertThat(created.expiresAt()).isEqualTo(NOW.plus(Duration.ofHours(24)));
        assertThat(persisted.getCreatedAt()).isEqualTo(NOW);
        assertThat(persisted.getExpiresAt()).isEqualTo(created.expiresAt());
        assertThat(persisted.getPasswordHash()).isNotEqualTo(created.password());
        assertThat(encoder.matches(created.password(), persisted.getPasswordHash())).isTrue();
    }
}
