package com.schoolrag.config;

import com.google.common.util.concurrent.RateLimiter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides a Guava RateLimiter for Gemini API calls (≈5 requests per minute).
 */
@Configuration
public class RateLimiterConfig {

    /**
     * 5 permits per minute => 5/60 permits per second.
     */
    @Bean
    public RateLimiter geminiRateLimiter() {
        return RateLimiter.create(5.0 / 60.0);
    }
}
