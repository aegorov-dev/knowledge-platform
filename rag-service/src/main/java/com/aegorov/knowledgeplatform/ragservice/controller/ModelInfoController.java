package com.aegorov.knowledgeplatform.ragservice.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ModelInfoController {

    private final String chatProvider;
    private final String embeddingProvider;
    private final String chatModel;
    private final String embeddingModel;
    private final int dimensions;

    public ModelInfoController(
            @Value("${knowledge-platform.llm.provider}") String chatProvider,
            @Value("${knowledge-platform.embedding.provider}") String embeddingProvider,
            @Value("${spring.ai.openai.chat.model}") String chatModel,
            @Value("${spring.ai.openai.embedding.model}") String embeddingModel,
            @Value("${knowledge-platform.embedding.dimensions}") int dimensions) {
        this.chatProvider = chatProvider;
        this.embeddingProvider = embeddingProvider;
        this.chatModel = chatModel;
        this.embeddingModel = embeddingModel;
        this.dimensions = dimensions;
    }

    @GetMapping("/api/v1/rag/model-info")
    public ModelInfo modelInfo() {
        return new ModelInfo(chatProvider, embeddingProvider,
                "openai".equals(chatProvider) ? chatModel : null,
                "openai".equals(embeddingProvider) ? embeddingModel : null, dimensions);
    }

    public record ModelInfo(String chatProvider, String embeddingProvider,
                            String chatModel, String embeddingModel, int dimensions) {}
}
