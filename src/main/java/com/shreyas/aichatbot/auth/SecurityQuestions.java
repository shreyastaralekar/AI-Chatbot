package com.shreyas.aichatbot.auth;

import java.util.List;
import java.util.Optional;

/** The fixed bank of security questions users can pick from at sign-up. */
public final class SecurityQuestions {

    public record Question(String key, String text) {
    }

    private static final List<Question> BANK = List.of(
            new Question("first-school", "What was the name of your first school?"),
            new Question("childhood-friend", "What was the first name of your best friend in childhood?"),
            new Question("birth-city", "In which city or town were you born?"),
            new Question("first-pet", "What was the name of your first pet?"),
            new Question("favourite-teacher", "What was the last name of your favourite teacher?"),
            new Question("first-phone", "What was the brand of your first mobile phone?"),
            new Question("grandmother-name", "What is your maternal grandmother's first name?"),
            new Question("first-employer", "What was the name of your first employer or internship company?"),
            new Question("childhood-street", "What was the name of the street you lived on as a child?"),
            new Question("favourite-book", "What is the title of your favourite book?"),
            new Question("dream-destination", "Which place have you always wanted to visit?"),
            new Question("first-vehicle", "What was the make of your first vehicle?")
    );

    private SecurityQuestions() {
    }

    public static List<Question> all() {
        return BANK;
    }

    public static Optional<Question> find(String key) {
        if (key == null) {
            return Optional.empty();
        }
        return BANK.stream().filter(q -> q.key().equals(key)).findFirst();
    }

    public static String textOf(String key) {
        return find(key).map(Question::text).orElse("Security question");
    }
}
