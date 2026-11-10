package com.loreapp.loreapp.service;

import com.loreapp.loreapp.entity.PasswordResetCode;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.PasswordResetCodeRepository;
import com.loreapp.loreapp.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

/** Forgotten password: a 6-digit code is e-mailed, and with it a new password can be chosen. */
@Service
public class PasswordResetService {

    public static final int CODE_MINUTES = 15;
    public static final int MAX_ATTEMPTS = 5;
    public static final int MIN_PASSWORD_LENGTH = 6;
    // Asking again within this time does nothing, so nobody can flood an inbox.
    private static final Duration MIN_BETWEEN_REQUESTS = Duration.ofSeconds(60);

    private static final String INVALID_CODE = "El codi és incorrecte o ha caducat";

    private final SecureRandom random = new SecureRandom();

    @Autowired private UserRepository userRepository;
    @Autowired private PasswordResetCodeRepository codeRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private MailService mailService;

    /**
     * Always ends the same way, whether the address belongs to an account or not, so nobody can use it to find
     * out who is registered.
     */
    @Transactional
    public void request(String rawEmail) {
        String email = normalize(rawEmail);
        Optional<User> found = userRepository.findByEmail(email);
        if (found.isEmpty()) return;
        User user = found.get();

        Optional<PasswordResetCode> previous = codeRepository.findByUser(user);
        if (previous.isPresent()) {
            if (previous.get().getCreatedAt().plus(MIN_BETWEEN_REQUESTS).isAfter(LocalDateTime.now())) return;
            codeRepository.delete(previous.get());
            codeRepository.flush();
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        PasswordResetCode entry = new PasswordResetCode();
        entry.setUser(user);
        entry.setCodeHash(passwordEncoder.encode(code));
        entry.setExpiresAt(LocalDateTime.now().plusMinutes(CODE_MINUTES));
        codeRepository.save(entry);

        mailService.send(user.getEmail(), "Codi per recuperar la contrasenya de LoreApp",
            "El teu codi és: " + code + "\n\n"
            + "Caduca d'ací a " + CODE_MINUTES + " minuts. Si no l'has demanat tu, ignora aquest missatge.");
    }

    /** Sets the new password when the code is right. A wrong guess counts; after a few, the code is discarded. */
    @Transactional(noRollbackFor = RuntimeException.class)
    public void reset(String rawEmail, String code, String newPassword) {
        if (newPassword == null || newPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new RuntimeException("La contrasenya ha de tindre almenys " + MIN_PASSWORD_LENGTH + " caràcters");
        }
        User user = userRepository.findByEmail(normalize(rawEmail)).orElseThrow(() -> new RuntimeException(INVALID_CODE));
        PasswordResetCode entry = codeRepository.findByUser(user).orElseThrow(() -> new RuntimeException(INVALID_CODE));

        if (entry.getExpiresAt().isBefore(LocalDateTime.now())) {
            codeRepository.delete(entry);
            throw new RuntimeException(INVALID_CODE);
        }
        String given = code == null ? "" : code.trim();
        if (!passwordEncoder.matches(given, entry.getCodeHash())) {
            entry.setAttempts(entry.getAttempts() + 1);
            if (entry.getAttempts() >= MAX_ATTEMPTS) codeRepository.delete(entry);
            else codeRepository.save(entry);
            throw new RuntimeException(INVALID_CODE);
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        codeRepository.delete(entry);
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim();
    }
}
