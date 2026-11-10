package com.loreapp.loreapp.dto.response;

import java.time.LocalDateTime;

/**
 * A proposal to adopt someone, as the members of the group see it while it is being voted.
 * Only counts are shown, never who voted what. {@code myVote} is null while the viewer has not voted.
 */
public record AdopteeVoteResponse(
    Long id,
    Long groupId,
    String groupName,
    String name,
    String description,
    String photoUrl,
    String photoFullUrl,
    String proposedByName,
    LocalDateTime endsAt,
    int inFavor,
    int against,
    int voters,
    Boolean myVote,
    String status
) {}
