package com.schoolrag.config;

import com.schoolrag.observability.LangfuseTracker;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides a no‑op LangfuseTracker bean so that the Spring context can start during tests.
 * In a production setting you would replace this with the real Langfuse integration.
 */
@Configuration
public class LangfuseConfig {

    @Bean
    public LangfuseTracker langfuseTracker() {
        return new LangfuseTracker();
    }
}
