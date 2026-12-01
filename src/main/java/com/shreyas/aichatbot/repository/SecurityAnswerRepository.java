package com.shreyas.aichatbot.repository;

import com.shreyas.aichatbot.model.SecurityAnswer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SecurityAnswerRepository extends JpaRepository<SecurityAnswer, Long> {

    List<SecurityAnswer> findByUserId(Long userId);

    Optional<SecurityAnswer> findByUserIdAndQuestionKey(Long userId, String questionKey);

    void deleteByUserId(Long userId);
}
