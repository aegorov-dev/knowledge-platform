package com.aegorov.knowledgeplatform.ragservice.controller;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ModelInfoControllerTest {

    @Test
    void reportsConfiguredOpenAiModels() {
        var info = new ModelInfoController("openai", "openai", "gpt-4o-mini",
                "text-embedding-3-small", 768).modelInfo();
        assertEquals("gpt-4o-mini", info.chatModel());
        assertEquals("text-embedding-3-small", info.embeddingModel());
        assertEquals(768, info.dimensions());
    }

    @Test
    void doesNotPresentOpenAiModelsForStub() {
        var info = new ModelInfoController("stub", "stub", "gpt-4o-mini",
                "text-embedding-3-small", 768).modelInfo();
        assertEquals("stub", info.chatProvider());
        assertNull(info.chatModel());
        assertNull(info.embeddingModel());
    }
}
