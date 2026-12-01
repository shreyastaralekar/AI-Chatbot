package com.shreyas.aichatbot.auth;

import java.util.LinkedHashMap;
import java.util.Map;

/** Thrown when request data fails validation. Carries one message per field. */
public class ValidationException extends RuntimeException {

    private final Map<String, String> errors;

    public ValidationException(Map<String, String> errors) {
        super("Validation failed");
        this.errors = new LinkedHashMap<>(errors);
    }

    public ValidationException(String field, String message) {
        this(Map.of(field, message));
    }

    public Map<String, String> getErrors() {
        return errors;
    }
}
