package com.loreapp.loreapp.dto.response;

import java.time.LocalDateTime;

/**
 * An open vote, as the voters see it. Only counts are shown, never who voted what.
 * {@code myVote} is null while the viewer has not voted.
 */
public record NicknameVoteResponse(
    Long id,
    Long groupId,
    String groupName,
    Long targetId,
    String targetName,
    String text,
    String proposedByName,
    LocalDateTime endsAt,
    int inFavor,
    int against,
    int voters,
    Boolean myVote,
    String status
) {}
