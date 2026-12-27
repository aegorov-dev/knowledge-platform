package com.aegorov.knowledgeplatform.documentservice.config;

import com.aegorov.knowledgeplatform.documentservice.application.dto.DocumentUploadResponse;
import com.aegorov.knowledgeplatform.documentservice.application.service.DocumentUploadService;
import com.aegorov.knowledgeplatform.documentservice.controller.DocumentController;
import com.aegorov.knowledgeplatform.documentservice.controller.error.RestExceptionHandler;
import com.aegorov.knowledgeplatform.documentservice.persistence.DocumentStatus;
import com.aegorov.knowledgeplatform.documentservice.persistence.TemporaryAccountEntity;
import com.aegorov.knowledgeplatform.documentservice.persistence.TemporaryAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.junit.jupiter.api.BeforeEach;

import java.time.Clock;
import java.time.Duration;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DocumentController.class)
@AutoConfigureMockMvc
@Import({SecurityConfiguration.class,
        ClockConfiguration.class,
        RestExceptionHandler.class,
        ServletWebSecurityAutoConfiguration.class})
class SecurityConfigurationTest {

    private static final String DOCUMENTS_PATH = "/api/v1/documents";
    private static final String FILE_PART = "file";
    private static final String FILE_NAME = "doc.txt";
    private static final String DEMO_NAME = "demo-test";
    private static final String DEMO_PASSWORD = "test-password";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentUploadService documentUploadService;

    @MockitoBean
    private TemporaryAccountRepository accounts;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private Clock clock;

    @BeforeEach
    void activeDemoAccount() {
        when(accounts.findByUsernameAndExpiresAtAfter(eq(DEMO_NAME), any()))
                .thenReturn(java.util.Optional.of(new TemporaryAccountEntity(
                        DEMO_NAME, passwordEncoder.encode(DEMO_PASSWORD), clock.instant(),
                        clock.instant().plus(Duration.ofHours(1)))));
    }

    private MockMultipartFile file() {
        return new MockMultipartFile(FILE_PART, FILE_NAME, MediaType.TEXT_PLAIN_VALUE,
                "hello".getBytes());
    }

    @Test
    void unauthenticatedUploadReturns401() throws Exception {
        mockMvc.perform(multipart(DOCUMENTS_PATH).file(file()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userRoleUploadReturns403() throws Exception {
        mockMvc.perform(multipart(DOCUMENTS_PATH).file(file())
                        .with(user("plain-user").roles("USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void demoRoleUploadReturns202AndPassesOwnerToService() throws Exception {
        var response = new DocumentUploadResponse(
                UUID.randomUUID(), FILE_NAME, DocumentStatus.UPLOADED, Instant.now());
        when(documentUploadService.upload(any())).thenReturn(response);

        mockMvc.perform(multipart(DOCUMENTS_PATH).file(file())
                        .with(user(DEMO_NAME).roles("DEMO")))
                .andExpect(status().isAccepted());
        verify(documentUploadService).upload(any(), eq(DEMO_NAME));
    }

    @Test
    void validBasicCredentialsAllowUpload() throws Exception {
        var response = new DocumentUploadResponse(
                UUID.randomUUID(), FILE_NAME, DocumentStatus.UPLOADED, Instant.now());
        when(documentUploadService.upload(any())).thenReturn(response);

        mockMvc.perform(multipart(DOCUMENTS_PATH).file(file())
                        .with(httpBasic(DEMO_NAME, DEMO_PASSWORD)))
                .andExpect(status().isAccepted());
    }

    @Test
    void oldSharedCredentialsAreRejected() throws Exception {
        mockMvc.perform(multipart(DOCUMENTS_PATH).file(file())
                        .with(httpBasic("admin", "admin")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void actuatorHealthPermittedWithoutAuth() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isNotFound()); // Permitted by security rules (non-401/403)
    }
}
