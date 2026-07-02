package com.schoolrag.config;

import com.schoolrag.agents.*;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.service.AiServices;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * AIConfig — Bootstraps the AI infrastructure for the School RAG pipeline.
 *
 * This configuration registers and exposes the Gemini chat models and registers the LangChain4j 
 * AI service agents. It employs a multi-model configuration strategy utilizing different 
 * LLM temperature settings tailored for specific task characteristics (Reasoning vs. Formatting vs. Conversational Chat).
 */
@Configuration
public class AIConfig {

    private static final Logger log = LoggerFactory.getLogger(AIConfig.class);

    @Value("${google.api.key}")
    private String googleApiKey;

    // ─── Gemini Chat Model Beans (gemini-2.0-flash) ───────────────────────

    @Bean(name = "reasoningModel")
    public GoogleAiGeminiChatModel reasoningModel() {
        log.info("Creating reasoning Gemini model (temp=0.0) using gemini-2.0-flash...");
        return GoogleAiGeminiChatModel.builder()
                .apiKey(googleApiKey)
                .modelName("gemini-2.0-flash")
                .temperature(0.0)
                .maxOutputTokens(2048)
                .build();
    }

    @Bean(name = "formattingModel")
    public GoogleAiGeminiChatModel formattingModel() {
        log.info("Creating formatting Gemini model (temp=0.2) using gemini-2.0-flash...");
        return GoogleAiGeminiChatModel.builder()
                .apiKey(googleApiKey)
                .modelName("gemini-2.0-flash")
                .temperature(0.2)
                .maxOutputTokens(4096)
                .build();
    }

    @Bean(name = "chatModel")
    public GoogleAiGeminiChatModel chatModel() {
        log.info("Creating conversational Gemini model (temp=0.7) using gemini-2.0-flash...");
        return GoogleAiGeminiChatModel.builder()
                .apiKey(googleApiKey)
                .modelName("gemini-2.0-flash")
                .temperature(0.7)
                .maxOutputTokens(2048)
                .build();
    }

    // ─── Declarative AI Service Agent Registrations ─────────────────────────

    @Bean
    public TriageAgent triageAgent() {
        return AiServices.builder(TriageAgent.class)
                .chatLanguageModel(reasoningModel())
                .build();
    }

    @Bean
    public TableSelectorAgent tableSelectorAgent() {
        return AiServices.builder(TableSelectorAgent.class)
                .chatLanguageModel(reasoningModel())
                .build();
    }

    @Bean
    public SQLGeneratorAgent sqlGeneratorAgent() {
        return AiServices.builder(SQLGeneratorAgent.class)
                .chatLanguageModel(reasoningModel())
                .build();
    }

    @Bean
    public SQLRegeneratorAgent sqlRegeneratorAgent() {
        return AiServices.builder(SQLRegeneratorAgent.class)
                .chatLanguageModel(reasoningModel())
                .build();
    }

    @Bean
    public FormatAnswerAgent formatAnswerAgent() {
        return AiServices.builder(FormatAnswerAgent.class)
                .chatLanguageModel(formattingModel())
                .build();
    }

    @Bean
    public GeneralAssistant generalAssistant() {
        return AiServices.builder(GeneralAssistant.class)
                .chatLanguageModel(chatModel())
                .build();
    }
}
