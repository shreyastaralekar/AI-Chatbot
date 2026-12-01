package com.shreyas.aichatbot.auth;

import com.shreyas.aichatbot.dto.SecurityAnswerInput;
import com.shreyas.aichatbot.dto.SignupRequest;
import com.shreyas.aichatbot.dto.UpdateProfileRequest;
import com.shreyas.aichatbot.model.SecurityAnswer;
import com.shreyas.aichatbot.model.User;
import com.shreyas.aichatbot.repository.SecurityAnswerRepository;
import com.shreyas.aichatbot.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class AuthService {

    public static final int MAX_RESET_ATTEMPTS = 5;
    public static final Duration RESET_LOCK = Duration.ofMinutes(15);
    public static final Duration TOKEN_TTL = Duration.ofMinutes(10);
    public static final int REQUIRED_QUESTIONS = 3;

    public record UsernameStatus(boolean available, String message) {
    }

    public record Challenge(String challenge, String question) {
    }

    private record ValidAnswer(String questionKey, String normalizedAnswer) {
    }

    private final UserRepository userRepository;
    private final SecurityAnswerRepository answerRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final SecureRandom random = new SecureRandom();

    public AuthService(UserRepository userRepository,
                       SecurityAnswerRepository answerRepository,
                       PasswordEncoder passwordEncoder,
                       TokenService tokenService) {
        this.userRepository = userRepository;
        this.answerRepository = answerRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    // ===================================================================
    // Username availability (used for live checking on the sign-up form)
    // ===================================================================

    @Transactional(readOnly = true)
    public UsernameStatus checkUsername(String raw) {
        String username = AuthValidator.normalizeUsername(raw);
        String error = AuthValidator.validateUsername(username);
        if (error != null) {
            return new UsernameStatus(false, error);
        }
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            return new UsernameStatus(false, "That username is already taken.");
        }
        return new UsernameStatus(true, "Username is available.");
    }

    // ===================================================================
    // Sign-up
    // ===================================================================

    @Transactional
    public void signup(SignupRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();

        String name = AuthValidator.normalizeName(request.getName());
        String email = AuthValidator.normalizeEmail(request.getEmail());
        String username = AuthValidator.normalizeUsername(request.getUsername());
        String mobile = AuthValidator.normalizeMobile(request.getMobile());
        String password = request.getPassword();

        putIfError(errors, "name", AuthValidator.validateName(name));
        putIfError(errors, "email", AuthValidator.validateEmail(email));
        putIfError(errors, "username", AuthValidator.validateUsername(username));
        putIfError(errors, "mobile", AuthValidator.validateMobile(mobile));
        putIfError(errors, "password", AuthValidator.validatePassword(password, username, email));
        if (!errors.containsKey("password") && !password.equals(request.getConfirmPassword())) {
            errors.put("confirmPassword", "Passwords do not match.");
        }

        List<ValidAnswer> answers = validateAnswers(request.getSecurityAnswers(), errors);

        if (!errors.containsKey("username") && userRepository.existsByUsernameIgnoreCase(username)) {
            errors.put("username", "That username is already taken.");
        }
        if (!errors.containsKey("email") && userRepository.existsByEmailIgnoreCase(email)) {
            errors.put("email", "An account with this email already exists.");
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }

        User user = new User(username, passwordEncoder.encode(password), email, name, LocalDateTime.now());
        user.setMobile(mobile);
        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // Two people registering the same username/email at the same moment.
            throw new ValidationException("username", "That username or email was just taken. Please try another.");
        }
        saveAnswers(user.getId(), answers);
    }

    // ===================================================================
    // Forgot password (security-question flow)
    // ===================================================================

    /** Step 1: pick ONE random question out of the user's three. */
    @Transactional(readOnly = true)
    public Challenge startReset(String identifierRaw) {
        String identifier = identifierRaw == null ? "" : identifierRaw.trim();
        if (identifier.isEmpty() || identifier.length() > 150) {
            throw new ValidationException("identifier", "Enter your username or email address.");
        }

        User user = findUser(identifier)
                .orElseThrow(() -> new ValidationException("identifier", "We could not find an account with that username or email."));

        List<SecurityAnswer> answers = answerRepository.findByUserId(user.getId());
        if (answers.isEmpty()) {
            throw new ValidationException("identifier",
                    "This account has no security questions yet (it was created before they were introduced). "
                            + "Sign in and add them under Account Settings, or contact the administrator.");
        }
        assertNotLocked(user);

        SecurityAnswer picked = answers.get(random.nextInt(answers.size()));
        String token = tokenService.issue(TokenService.KIND_CHALLENGE, user.getId(), picked.getQuestionKey(),
                TOKEN_TTL, TokenService.fingerprint(user.getPassword()));
        return new Challenge(token, SecurityQuestions.textOf(picked.getQuestionKey()));
    }

    /** Step 2: check the answer. Returns a single-use reset token on success. */
    @Transactional(noRollbackFor = ValidationException.class)
    public String verifyAnswer(String challengeToken, String answerRaw) {
        TokenService.Claims claims = tokenService.parse(challengeToken, TokenService.KIND_CHALLENGE)
                .orElseThrow(() -> new ValidationException("challenge", "This session has expired. Please start again."));

        User user = userRepository.findById(claims.userId())
                .filter(u -> TokenService.fingerprint(u.getPassword()).equals(claims.fingerprint()))
                .orElseThrow(() -> new ValidationException("challenge", "This session has expired. Please start again."));

        assertNotLocked(user);

        String normalized = AuthValidator.normalizeAnswer(answerRaw);
        if (normalized.isEmpty()) {
            throw new ValidationException("answer", "Please enter your answer.");
        }

        SecurityAnswer stored = answerRepository.findByUserIdAndQuestionKey(user.getId(), claims.questionKey())
                .orElseThrow(() -> new ValidationException("challenge", "This session has expired. Please start again."));

        if (!passwordEncoder.matches(normalized, stored.getAnswerHash())) {
            int attempts = user.getResetAttempts() + 1;
            if (attempts >= MAX_RESET_ATTEMPTS) {
                user.setResetAttempts(0);
                user.setResetLockedUntil(LocalDateTime.now().plus(RESET_LOCK));
                userRepository.save(user);
                throw new ValidationException("answer", lockedMessage(user));
            }
            user.setResetAttempts(attempts);
            userRepository.save(user);
            int left = MAX_RESET_ATTEMPTS - attempts;
            throw new ValidationException("answer",
                    "That answer is not correct. " + left + (left == 1 ? " attempt" : " attempts") + " remaining.");
        }

        user.setResetAttempts(0);
        user.setResetLockedUntil(null);
        userRepository.save(user);
        return tokenService.issue(TokenService.KIND_RESET, user.getId(), "-", TOKEN_TTL,
                TokenService.fingerprint(user.getPassword()));
    }

    /** Step 3: set the new password. The token stops working as soon as the password changes. */
    @Transactional
    public void resetPassword(String resetToken, String newPassword, String confirmPassword) {
        TokenService.Claims claims = tokenService.parse(resetToken, TokenService.KIND_RESET)
                .orElseThrow(() -> new ValidationException("token", "This reset link has expired. Please start again."));

        User user = userRepository.findById(claims.userId())
                .filter(u -> TokenService.fingerprint(u.getPassword()).equals(claims.fingerprint()))
                .orElseThrow(() -> new ValidationException("token", "This reset link has expired. Please start again."));

        String error = AuthValidator.validatePassword(newPassword, user.getUsername(), user.getEmail());
        if (error != null) {
            throw new ValidationException("newPassword", error);
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new ValidationException("confirmPassword", "Passwords do not match.");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setResetAttempts(0);
        user.setResetLockedUntil(null);
        userRepository.save(user);
    }

    // ===================================================================
    // Profile
    // ===================================================================

    @Transactional(readOnly = true)
    public Map<String, Object> profileOf(String principalName) {
        User user = requireUser(principalName);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", user.getUsername());
        body.put("name", user.getName());
        body.put("email", user.getEmail());
        body.put("mobile", user.getMobile() == null ? "" : user.getMobile());
        body.put("hasSecurityQuestions", !answerRepository.findByUserId(user.getId()).isEmpty());
        return body;
    }

    @Transactional
    public void updateProfile(String principalName, UpdateProfileRequest request) {
        User user = requireUser(principalName);
        Map<String, String> errors = new LinkedHashMap<>();

        if (request.getName() != null && !request.getName().isBlank()) {
            String name = AuthValidator.normalizeName(request.getName());
            String nameError = AuthValidator.validateName(name);
            if (nameError != null) errors.put("name", nameError); else user.setName(name);
        }

        if (request.getNewPassword() != null && !request.getNewPassword().isBlank()) {
            if (request.getCurrentPassword() == null || request.getCurrentPassword().isBlank()) {
                errors.put("currentPassword", "Enter your current password to change it.");
            } else if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
                errors.put("currentPassword", "Current password is incorrect.");
            } else {
                String pwError = AuthValidator.validatePassword(request.getNewPassword(), user.getUsername(), user.getEmail());
                if (pwError != null) {
                    errors.put("newPassword", pwError);
                } else if (request.getNewPassword().equals(request.getCurrentPassword())) {
                    errors.put("newPassword", "New password must be different from the current one.");
                } else if (!request.getNewPassword().equals(request.getConfirmPassword())) {
                    errors.put("confirmPassword", "Passwords do not match.");
                } else {
                    user.setPassword(passwordEncoder.encode(request.getNewPassword()));
                }
            }
        }

        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        userRepository.save(user);
    }

    @Transactional
    public void replaceSecurityQuestions(String principalName, String currentPassword, List<SecurityAnswerInput> inputs) {
        User user = requireUser(principalName);
        Map<String, String> errors = new LinkedHashMap<>();

        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPassword())) {
            errors.put("currentPassword", "Current password is incorrect.");
        }
        List<ValidAnswer> answers = validateAnswers(inputs, errors);
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        answerRepository.deleteByUserId(user.getId());
        answerRepository.flush();
        saveAnswers(user.getId(), answers);
    }

    // ===================================================================
    // Helpers
    // ===================================================================

    private Optional<User> findUser(String identifier) {
        return userRepository.findByUsernameIgnoreCase(identifier)
                .or(() -> userRepository.findByEmailIgnoreCase(identifier));
    }

    private User requireUser(String principalName) {
        return findUser(principalName == null ? "" : principalName)
                .orElseThrow(() -> new IllegalStateException("User not found"));
    }

    private void assertNotLocked(User user) {
        LocalDateTime until = user.getResetLockedUntil();
        if (until != null && until.isAfter(LocalDateTime.now())) {
            throw new ValidationException("answer", lockedMessage(user));
        }
    }

    private String lockedMessage(User user) {
        long minutes = Math.max(1, Duration.between(LocalDateTime.now(), user.getResetLockedUntil()).toMinutes() + 1);
        return "Too many incorrect attempts. Please try again in " + minutes + (minutes == 1 ? " minute." : " minutes.");
    }

    private void putIfError(Map<String, String> errors, String field, String message) {
        if (message != null) errors.put(field, message);
    }

    /** Exactly three different questions from the bank, each with a usable answer. */
    private List<ValidAnswer> validateAnswers(List<SecurityAnswerInput> inputs, Map<String, String> errors) {
        List<ValidAnswer> valid = new ArrayList<>();
        if (inputs == null || inputs.size() != REQUIRED_QUESTIONS) {
            errors.put("questions", "Please choose and answer exactly " + REQUIRED_QUESTIONS + " security questions.");
            return valid;
        }
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < inputs.size(); i++) {
            SecurityAnswerInput in = inputs.get(i);
            String field = "answer" + (i + 1);
            if (in == null || SecurityQuestions.find(in.getQuestionKey()).isEmpty()) {
                errors.put("question" + (i + 1), "Choose a question.");
                continue;
            }
            if (!seen.add(in.getQuestionKey())) {
                errors.put("question" + (i + 1), "Each question can only be used once.");
                continue;
            }
            String normalized = AuthValidator.normalizeAnswer(in.getAnswer());
            String error = AuthValidator.validateAnswer(normalized);
            if (error != null) {
                errors.put(field, error);
            } else {
                valid.add(new ValidAnswer(in.getQuestionKey(), normalized));
            }
        }
        return valid;
    }

    private void saveAnswers(Long userId, List<ValidAnswer> answers) {
        for (ValidAnswer a : answers) {
            answerRepository.save(new SecurityAnswer(userId, a.questionKey(), passwordEncoder.encode(a.normalizedAnswer())));
        }
    }
}
