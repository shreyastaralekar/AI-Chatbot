package com.shreyas.aichatbot.model;

import jakarta.persistence.*;

/**
 * One security question + (hashed) answer belonging to a user.
 * The answer is normalised (trimmed, lower-cased, punctuation removed) and BCrypt-hashed,
 * so it is never stored or logged in plain text.
 */
@Entity
@Table(
        name = "user_security_answers",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "question_key"})
)
public class SecurityAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "question_key", nullable = false, length = 50)
    private String questionKey;

    @Column(name = "answer_hash", nullable = false, length = 255)
    private String answerHash;

    public SecurityAnswer() {
    }

    public SecurityAnswer(Long userId, String questionKey, String answerHash) {
        this.userId = userId;
        this.questionKey = questionKey;
        this.answerHash = answerHash;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getQuestionKey() { return questionKey; }
    public String getAnswerHash() { return answerHash; }
}
