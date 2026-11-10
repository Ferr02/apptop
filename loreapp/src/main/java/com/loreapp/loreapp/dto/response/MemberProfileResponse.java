package com.loreapp.loreapp.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * What a member of a group sees on the profile of another member (never the email).
 * {@code username} is what to show as the name: the nickname the group has voted for while it is active.
 * In that case {@code realName} holds the real username (small, next to it) and {@code nicknameUntil} when it ends.
 * Both are null when there is no active nickname.
 */
public record MemberProfileResponse(
    Long id,
    String username,
    String description,
    String role,
    LocalDateTime joinedAt,
    boolean self,
    String photoUrl,
    String photoFullUrl,
    List<NicknameResponse> nicknames,
    String realName,
    LocalDateTime nicknameUntil
) {}
