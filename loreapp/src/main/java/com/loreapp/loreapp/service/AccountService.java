package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.response.AuthResponse;
import com.loreapp.loreapp.dto.response.UserResponse;
import com.loreapp.loreapp.entity.GroupMember;
import com.loreapp.loreapp.entity.NicknameVote;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.entity.VoteStatus;
import com.loreapp.loreapp.repository.*;
import com.loreapp.loreapp.security.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/** What a user can do with their own account: change the name, the e-mail or the password, and delete it. */
@Service
public class AccountService {

    /** Deleted accounts get an address of this (non-existent) domain: it marks them, and frees the real address. */
    public static final String DELETED_DOMAIN = "@deleted.invalid";

    @Autowired private UserService userService;
    @Autowired private GroupService groupService;
    @Autowired private UserRepository userRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private DeviceTokenRepository deviceTokenRepository;
    @Autowired private PasswordResetCodeRepository codeRepository;
    @Autowired private JoinRequestRepository joinRequestRepository;
    @Autowired private ChatReadRepository chatReadRepository;
    @Autowired private NicknameRepository nicknameRepository;
    @Autowired private NicknameVoteRepository nicknameVoteRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private MediaStorage storage;

    @Transactional
    public UserResponse changeUsername(String email, String rawUsername) {
        User user = userService.getByEmail(email);
        String username = rawUsername.trim();
        if (!username.equals(user.getUsername())) {
            if (userRepository.existsByUsername(username)) {
                throw new RuntimeException("Nom d'usuari ja en ús");
            }
            user.setUsername(username);
            userRepository.save(user);
        }
        return UserResponse.from(user, storage);
    }

    /** The session token carries the e-mail, so a new one is returned. Asks for the password. */
    @Transactional
    public AuthResponse changeEmail(String email, String rawEmail, String password) {
        User user = userService.getByEmail(email);
        checkPassword(user, password);
        String newEmail = rawEmail.trim();
        if (!newEmail.equals(user.getEmail())) {
            if (userRepository.existsByEmail(newEmail) || newEmail.endsWith(DELETED_DOMAIN)) {
                throw new RuntimeException("Email ja en ús");
            }
            user.setEmail(newEmail);
            userRepository.save(user);
            codeRepository.findByUser(user).ifPresent(codeRepository::delete);   // sent to the old address
        }
        return new AuthResponse(jwtUtil.generateToken(user.getEmail()), user.getId(), user.getUsername(), user.getEmail());
    }

    @Transactional
    public void changePassword(String email, String currentPassword, String newPassword) {
        User user = userService.getByEmail(email);
        checkPassword(user, currentPassword);
        if (newPassword.length() < PasswordResetService.MIN_PASSWORD_LENGTH) {
            throw new RuntimeException("La contrasenya ha de tindre almenys "
                + PasswordResetService.MIN_PASSWORD_LENGTH + " caràcters");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    /**
     * Deletes the account: every personal datum goes (name, e-mail, password, description, picture, nicknames, phones) and
     * the user leaves all their groups. What they put in the groups (events, photos, comments, messages) stays, signed
     * "Usuari eliminat", so the others do not lose their memories. The row itself remains because that content points to it.
     */
    @Transactional
    public void delete(String email, String password) {
        User user = userService.getByEmail(email);
        checkPassword(user, password);

        for (GroupMember membership : groupMemberRepository.findByUser(user)) {
            groupService.leave(email, membership.getGroup().getId());   // also hands over the administration
        }
        deviceTokenRepository.deleteByUser(user);
        codeRepository.findByUser(user).ifPresent(codeRepository::delete);
        joinRequestRepository.deleteAll(joinRequestRepository.findByUser(user));
        chatReadRepository.deleteByUser(user);
        nicknameRepository.deleteAll(nicknameRepository.findByTargetOrderByCreatedAtAsc(user));
        for (NicknameVote vote : nicknameVoteRepository.findByTarget(user)) {
            if (vote.getStatus() == VoteStatus.OPEN) vote.setStatus(VoteStatus.REJECTED);
            vote.setActiveUntil(LocalDateTime.now());
            nicknameVoteRepository.save(vote);
        }

        String photo = user.getPhotoPublicId();
        user.setUsername("Usuari eliminat #" + user.getId());
        user.setEmail("user-" + user.getId() + DELETED_DOMAIN);
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setDescription(null);
        user.setPhotoPublicId(null);
        user.setPhotoVersion(null);
        user.setPhotoFormat(null);
        userRepository.save(user);
        if (photo != null) {
            try { storage.delete(photo); } catch (RuntimeException ignored) { }
        }
    }

    // A RuntimeException (400), not a 401: the app would take a 401 for an expired session and sign out.
    private void checkPassword(User user, String password) {
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new RuntimeException("La contrasenya no és correcta");
        }
    }
}
