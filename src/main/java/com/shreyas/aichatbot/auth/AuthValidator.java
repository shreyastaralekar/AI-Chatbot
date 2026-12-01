package com.shreyas.aichatbot.auth;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * All sign-up / profile validation rules live here (pure functions, no Spring dependencies)
 * so they are easy to unit test. The browser mirrors these rules for instant feedback,
 * but the server is always the source of truth.
 *
 * Every validateXxx method returns {@code null} when the value is valid,
 * otherwise a short human-readable message.
 */
public final class AuthValidator {

    // GitHub-style: 3-39 chars, letters/digits/single hyphens, cannot start or end with a hyphen.
    public static final Pattern USERNAME = Pattern.compile("^[a-z0-9](?:[a-z0-9]|-(?=[a-z0-9])){2,38}$");

    private static final Pattern EMAIL = Pattern.compile(
            "^[A-Za-z0-9](?:[A-Za-z0-9._%+\\-]{0,62}[A-Za-z0-9])?@(?:[A-Za-z0-9](?:[A-Za-z0-9\\-]{0,61}[A-Za-z0-9])?\\.)+[A-Za-z]{2,24}$");

    private static final Pattern NAME = Pattern.compile("^\\p{L}[\\p{L}\\p{M}'’.\\- ]*$");

    private static final Pattern E164 = Pattern.compile("^\\+[1-9]\\d{7,14}$");
    private static final Pattern INDIA_MOBILE = Pattern.compile("^\\+91[6-9]\\d{9}$");

    public static final int PASSWORD_MIN = 8;
    public static final int PASSWORD_MAX = 64;

    private static final Set<String> RESERVED_USERNAMES = Set.of(
            "admin", "administrator", "root", "support", "help", "api", "login", "logout", "signup",
            "register", "profile", "settings", "about", "system", "null", "undefined", "moderator",
            "staff", "security", "www", "mail", "static", "css", "js", "images", "ai", "mentor",
            "aimentor", "ai-mentor", "official", "test", "user", "username"
    );

    private static final Set<String> COMMON_PASSWORDS = Set.of(
            "password", "password1", "password123", "passw0rd", "qwerty123", "qwertyuiop",
            "123456789", "1234567890", "12345678", "iloveyou", "admin123", "welcome1",
            "welcome123", "letmein123", "abc12345", "abcd1234", "changeme", "india123",
            "google123", "football1", "monkey123", "dragon123", "master123"
    );

    private AuthValidator() {
    }

    // -------------------------------------------------------------------
    // Normalisation
    // -------------------------------------------------------------------

    public static String normalizeName(String raw) {
        if (raw == null) return "";
        return Normalizer.normalize(raw, Normalizer.Form.NFC).trim().replaceAll("\\s+", " ");
    }

    public static String normalizeEmail(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }

    public static String normalizeUsername(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }

    /** Strips spaces, dashes, dots and brackets. Keeps a leading '+'. */
    public static String normalizeMobile(String raw) {
        if (raw == null) return "";
        return raw.trim().replaceAll("[\\s\\-().]", "");
    }

    /** Security answers are compared case-, spacing- and punctuation-insensitively. */
    public static String normalizeAnswer(String raw) {
        if (raw == null) return "";
        String s = Normalizer.normalize(raw, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        s = s.replaceAll("[^\\p{L}\\p{N}\\s]", "");
        return s.trim().replaceAll("\\s+", " ");
    }

    // -------------------------------------------------------------------
    // Validation
    // -------------------------------------------------------------------

    public static String validateName(String name) {
        if (name == null || name.isEmpty()) return "Full name is required.";
        if (name.length() < 2) return "Full name must be at least 2 characters.";
        if (name.length() > 60) return "Full name must be at most 60 characters.";
        if (!NAME.matcher(name).matches()) {
            return "Use letters only (spaces, apostrophes, hyphens and dots are allowed).";
        }
        return null;
    }

    public static String validateEmail(String email) {
        if (email == null || email.isEmpty()) return "Email address is required.";
        if (email.length() > 150) return "Email address is too long.";
        if (email.contains("..") || !EMAIL.matcher(email).matches()) {
            return "Enter a valid email address, for example name@example.com.";
        }
        return null;
    }

    public static String validateUsername(String username) {
        if (username == null || username.isEmpty()) return "Username is required.";
        if (username.length() < 3) return "Username must be at least 3 characters.";
        if (username.length() > 39) return "Username must be at most 39 characters.";
        if (username.startsWith("-") || username.endsWith("-")) {
            return "Username cannot start or end with a hyphen.";
        }
        if (username.contains("--")) return "Username cannot contain consecutive hyphens.";
        if (!USERNAME.matcher(username).matches()) {
            return "Use only letters, numbers and single hyphens.";
        }
        if (RESERVED_USERNAMES.contains(username)) return "That username is reserved. Please choose another.";
        return null;
    }

    public static String validateMobile(String mobile) {
        if (mobile == null || mobile.isEmpty()) return "Mobile number is required.";
        if (!E164.matcher(mobile).matches()) {
            return "Enter a valid mobile number with country code, for example +919876543210.";
        }
        if (mobile.startsWith("+91") && !INDIA_MOBILE.matcher(mobile).matches()) {
            return "Indian mobile numbers must have 10 digits and start with 6, 7, 8 or 9.";
        }
        return null;
    }

    /**
     * @param username used to reject passwords that contain it (may be null)
     * @param email    used to reject passwords that contain its local part (may be null)
     */
    public static String validatePassword(String password, String username, String email) {
        if (password == null || password.isEmpty()) return "Password is required.";
        if (password.length() < PASSWORD_MIN) return "Password must be at least " + PASSWORD_MIN + " characters.";
        if (password.length() > PASSWORD_MAX) return "Password must be at most " + PASSWORD_MAX + " characters.";
        if (password.chars().anyMatch(Character::isWhitespace)) return "Password cannot contain spaces.";
        if (password.chars().noneMatch(Character::isUpperCase)) return "Add at least one uppercase letter.";
        if (password.chars().noneMatch(Character::isLowerCase)) return "Add at least one lowercase letter.";
        if (password.chars().noneMatch(Character::isDigit)) return "Add at least one number.";
        if (password.chars().allMatch(c -> Character.isLetterOrDigit(c))) return "Add at least one special character, e.g. ! @ # $ %.";
        String lower = password.toLowerCase(Locale.ROOT);
        if (isCommonPassword(lower)) return "That password is too common. Please choose a stronger one.";
        if (username != null && username.length() >= 3 && lower.contains(username.toLowerCase(Locale.ROOT))) {
            return "Password cannot contain your username.";
        }
        if (email != null && email.contains("@")) {
            String local = email.substring(0, email.indexOf('@')).toLowerCase(Locale.ROOT);
            if (local.length() >= 4 && lower.contains(local)) return "Password cannot contain your email name.";
        }
        return null;
    }

    /** Catches "Password1!" and "qwerty123#" as well as the exact entries in the list. */
    private static boolean isCommonPassword(String lowerCase) {
        String stripped = lowerCase.replaceAll("[^\\p{L}\\p{N}]", "");
        return COMMON_PASSWORDS.contains(lowerCase)
                || COMMON_PASSWORDS.contains(stripped)
                || stripped.contains("password")
                || stripped.contains("qwerty")
                || stripped.contains("12345678");
    }

    public static String validateAnswer(String normalizedAnswer) {
        if (normalizedAnswer == null || normalizedAnswer.isEmpty()) return "Answer is required.";
        if (normalizedAnswer.length() < 3) return "Answer must be at least 3 characters.";
        if (normalizedAnswer.length() > 60) return "Answer must be at most 60 characters.";
        return null;
    }
}
