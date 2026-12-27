package com.aegorov.knowledgeplatform.ragservice.controller;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.reactive.server.WebTestClient;

import com.aegorov.knowledgeplatform.ragservice.TestcontainersConfiguration;
import com.aegorov.knowledgeplatform.ragservice.application.embedding.StubEmbeddingModel;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end coverage of the RAG HTTP surface: role-based security plus the
 * streaming chat and diagnostics search endpoints, against a fixture chunk table.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RagChatWebSecurityTest {

    private static final String QUESTION = "What are common interview questions about Java?";
    private static final String USER_ONE = "demo-one";
    private static final String USER_TWO = "demo-two";
    private static final UUID DOC_ONE = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000001");
    private static final UUID DOC_TWO = UUID.fromString("bbbbbbbb-0000-0000-0000-000000000002");

    private final StubEmbeddingModel embeddingModel = new StubEmbeddingModel(768);

    @LocalServerPort
    private int port;

    private WebTestClient webTestClient;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient.bindToServer()
                .baseUrl("http://localhost:" + port)
                .responseTimeout(Duration.ofSeconds(30))
                .build();
        jdbcClient.sql("CREATE EXTENSION IF NOT EXISTS vector").update();
        jdbcClient.sql("CREATE SCHEMA IF NOT EXISTS indexing_service").update();
        jdbcClient.sql("""
                CREATE TABLE IF NOT EXISTS indexing_service.indexed_documents (
                    document_id UUID PRIMARY KEY,
                    file_name VARCHAR(255) NOT NULL,
                    owner_id VARCHAR(64) NOT NULL DEFAULT 'legacy'
                )
                """).update();
        jdbcClient.sql("""
                CREATE TABLE IF NOT EXISTS indexing_service.document_chunks (
                    id UUID PRIMARY KEY,
                    document_id UUID NOT NULL,
                    chunk_index INT NOT NULL,
                    content TEXT NOT NULL,
                    embedding vector(768),
                    created_at TIMESTAMP WITH TIME ZONE NOT NULL
                )
                """).update();
        jdbcClient.sql("TRUNCATE indexing_service.document_chunks").update();
        jdbcClient.sql("TRUNCATE indexing_service.indexed_documents").update();
        jdbcClient.sql("CREATE TABLE IF NOT EXISTS public.demo_accounts (username VARCHAR(64) PRIMARY KEY, password_hash VARCHAR(100) NOT NULL, created_at TIMESTAMP WITH TIME ZONE NOT NULL, expires_at TIMESTAMP WITH TIME ZONE NOT NULL)").update();
        jdbcClient.sql("DELETE FROM public.demo_accounts").update();
        insertAccount(USER_ONE, "one-password");
        insertAccount(USER_TWO, "two-password");
        insertChunk(DOC_ONE, QUESTION, USER_ONE);
        insertChunk(DOC_TWO, QUESTION, USER_TWO);
    }

    @Test
    void searchRequiresAuthentication() {
        webTestClient.post().uri("/api/v1/rag/search")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"question\":\"%s\"}".formatted(QUESTION))
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void authenticatedUserCanSearch() {
        webTestClient.post().uri("/api/v1/rag/search")
                .headers(headers -> headers.setBasicAuth(USER_ONE, "one-password"))
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"question\":\"%s\"}".formatted(QUESTION))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(1)
                .jsonPath("$[0].documentId").isEqualTo(DOC_ONE.toString());
    }

    @Test
    void searchNeverReturnsAnotherAccountsDocuments() {
        webTestClient.post().uri("/api/v1/rag/search")
                .headers(headers -> headers.setBasicAuth(USER_TWO, "two-password"))
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"question\":\"%s\"}".formatted(QUESTION))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(1)
                .jsonPath("$[0].documentId").isEqualTo(DOC_TWO.toString());
    }

    @Test
    void authenticatedUserCanChatAndReceivesStreamedProtocol() {
        String body = webTestClient.post().uri("/api/v1/rag/chat")
                .headers(headers -> headers.setBasicAuth(USER_ONE, "one-password"))
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_NDJSON)
                .bodyValue("{\"question\":\"%s\"}".formatted(QUESTION))
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).contains("\"type\":\"META\"");
        assertThat(body).contains("\"type\":\"SOURCES\"");
        assertThat(body).contains("\"type\":\"DELTA\"");
        assertThat(body).contains("\"type\":\"DONE\"");
    }

    @Test
    void blankQuestionIsRejected() {
        webTestClient.post().uri("/api/v1/rag/chat")
                .headers(headers -> headers.setBasicAuth(USER_ONE, "one-password"))
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"question\":\"  \"}")
                .exchange()
                .expectStatus().isBadRequest();
    }

    private void insertAccount(String username, String password) {
        jdbcClient.sql("""
                        INSERT INTO public.demo_accounts (username, password_hash, created_at, expires_at)
                        VALUES (:username, :hash, :createdAt, :expiresAt)
                        """)
                .param("username", username)
                .param("hash", passwordEncoder.encode(password))
                .param("createdAt", OffsetDateTime.now(ZoneOffset.UTC))
                .param("expiresAt", OffsetDateTime.now(ZoneOffset.UTC).plusDays(1))
                .update();
    }

    private void insertChunk(UUID documentId, String content, String ownerId) {
        jdbcClient.sql("INSERT INTO indexing_service.indexed_documents (document_id, file_name, owner_id) VALUES (:documentId, :fileName, :ownerId)")
                .param("documentId", documentId)
                .param("fileName", documentId + ".txt")
                .param("ownerId", ownerId)
                .update();
        jdbcClient.sql("""
                        INSERT INTO indexing_service.document_chunks
                            (id, document_id, chunk_index, content, embedding, created_at)
                        VALUES (:id, :documentId, 0, :content, CAST(:embedding AS vector), :createdAt)
                        """)
                .param("id", UUID.randomUUID())
                .param("documentId", documentId)
                .param("content", content)
                .param("embedding", toVectorLiteral(embeddingModel.embed(content)))
                .param("createdAt", OffsetDateTime.now(ZoneOffset.UTC))
                .update();
    }

    private static String toVectorLiteral(float[] embedding) {
        StringBuilder builder = new StringBuilder(embedding.length * 8 + 2);
        builder.append('[');
        for (int i = 0; i < embedding.length; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(embedding[i]);
        }
        builder.append(']');
        return builder.toString();
    }
}
