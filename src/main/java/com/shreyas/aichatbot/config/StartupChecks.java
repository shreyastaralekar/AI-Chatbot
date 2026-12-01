package com.shreyas.aichatbot.config;

import org.springframework.core.env.ConfigurableEnvironment;

import java.util.ArrayList;
import java.util.List;

/**
 * Fails the start-up immediately - with a clear message - when a required secret is missing.
 * (Spring Boot would otherwise quietly use the literal text "${GEMINI_API_KEY}" as the key
 * and the app would only break later, on the first chat message.)
 */
public final class StartupChecks {

    private StartupChecks() {
    }

    public static void verify(ConfigurableEnvironment environment) {
        List<String> missing = new ArrayList<>();

        if (isMissing(environment, "spring.ai.google.genai.api-key")) {
            missing.add("GEMINI_API_KEY  (your Google Gemini API key)");
        }
        if (isMissing(environment, "spring.datasource.url")) {
            missing.add("DB_URL, DB_USERNAME, DB_PASSWORD  (MySQL connection - only the 'dev' profile has defaults)");
        }

        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                    "\n\nMissing required configuration:\n  - " + String.join("\n  - ", missing)
                            + "\n\nSet them as environment variables, or copy .env.example to .env (next to pom.xml) and fill it in.\n");
        }
    }

    private static boolean isMissing(ConfigurableEnvironment environment, String key) {
        try {
            String value = environment.getProperty(key);
            return value == null || value.isBlank() || value.contains("${");
        } catch (IllegalArgumentException unresolvedPlaceholder) {
            return true;
        }
    }
}
