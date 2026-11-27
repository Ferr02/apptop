package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.response.InviteResponse;
import com.loreapp.loreapp.entity.InviteCode;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.InviteCodeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * Registration by invitation. Only the owners of the app (their e-mails are in {@code invite.admin-emails}, kept out of the
 * repository) create the codes; each code creates one account within {@link #VALID_DAYS} days.
 */
@Service
public class InviteService {

    public static final int VALID_DAYS = 14;
    static final int LENGTH = 8;
    // No 0/O, 1/I/L: a code is often read out or typed from a screenshot.
    static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final String INVALID = "El codi d'invitació no és vàlid o ja s'ha utilitzat";

    private final SecureRandom random = new SecureRandom();

    @Autowired private InviteCodeRepository inviteRepository;
    @Autowired private UserService userService;

    @Value("${invite.required:true}") private boolean required;
    @Value("${invite.admin-emails:}") private String adminEmails;

    /** The usable code behind what was typed, or null if this server does not ask for codes. Throws if it is no good. */
    public InviteCode check(String typed) {
        if (!required) return null;
        InviteCode invite = inviteRepository.findByCode(normalize(typed))
            .orElseThrow(() -> new RuntimeException(INVALID));
        if (!"ACTIVE".equals(status(invite.isRevoked(), invite.getUsedBy() != null, invite.getExpiresAt(), LocalDateTime.now()))) {
            throw new RuntimeException(INVALID);
        }
        return invite;
    }

    /** Spends the code on the account just created; call it in the same transaction, so a lost race undoes the account. */
    public void use(InviteCode invite, User user) {
        if (invite != null && inviteRepository.claim(invite.getId(), user, LocalDateTime.now()) != 1) {
            throw new RuntimeException(INVALID);
        }
    }

    public boolean canInvite(String email) {
        return isAdmin(adminEmails, email);
    }

    @Transactional
    public InviteResponse create(String email) {
        requireAdmin(email);
        InviteCode invite = new InviteCode();
        String code;
        do {
            code = generate(random);
        } while (inviteRepository.findByCode(code).isPresent());
        invite.setCode(code);
        invite.setCreatedBy(userService.getByEmail(email));
        invite.setExpiresAt(LocalDateTime.now().plusDays(VALID_DAYS));
        return response(inviteRepository.save(invite), LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    public List<InviteResponse> list(String email) {
        requireAdmin(email);
        LocalDateTime now = LocalDateTime.now();
        return inviteRepository.findTop30ByOrderByCreatedAtDesc().stream().map(invite -> response(invite, now)).toList();
    }

    /** A code not used yet stops working. */
    @Transactional
    public void revoke(String email, Long id) {
        requireAdmin(email);
        InviteCode invite = inviteRepository.findById(id).orElseThrow(() -> new RuntimeException("Codi no trobat"));
        if (invite.getUsedBy() != null) throw new RuntimeException("Este codi ja s'ha utilitzat");
        invite.setRevoked(true);
        inviteRepository.save(invite);
    }

    private void requireAdmin(String email) {
        if (!canInvite(email)) throw new RuntimeException("No pots gestionar invitacions");
    }

    private static InviteResponse response(InviteCode invite, LocalDateTime now) {
        String status = status(invite.isRevoked(), invite.getUsedBy() != null, invite.getExpiresAt(), now);
        long daysLeft = "ACTIVE".equals(status) ? (Duration.between(now, invite.getExpiresAt()).toHours() + 23) / 24 : 0;
        return new InviteResponse(invite.getId(), format(invite.getCode()), status, daysLeft,
            invite.getUsedBy() == null ? null : invite.getUsedBy().getUsername());
    }

    static String status(boolean revoked, boolean used, LocalDateTime expiresAt, LocalDateTime now) {
        if (used) return "USED";
        if (revoked) return "REVOKED";
        return expiresAt.isAfter(now) ? "ACTIVE" : "EXPIRED";
    }

    static boolean isAdmin(String adminEmails, String email) {
        return email != null && Arrays.stream(adminEmails.split(","))
            .map(String::trim).anyMatch(admin -> !admin.isEmpty() && admin.equalsIgnoreCase(email));
    }

    static String generate(SecureRandom random) {
        StringBuilder code = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        return code.toString();
    }

    /** Capitals, hyphens and spaces do not matter when typing a code. */
    static String normalize(String typed) {
        return typed == null ? "" : typed.replaceAll("[\\s-]", "").toUpperCase();
    }

    static String format(String code) {
        return code.substring(0, 4) + "-" + code.substring(4);
    }
}
