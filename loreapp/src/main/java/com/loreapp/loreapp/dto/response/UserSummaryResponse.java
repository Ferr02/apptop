package com.loreapp.loreapp.dto.response;

import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.service.MediaStorage;

/** A user as other people see them in lists and search results: no email. */
public record UserSummaryResponse(Long id, String username, String description, String photoUrl) {
    public static UserSummaryResponse from(User user, MediaStorage storage) {
        return from(user, storage, user.getUsername());
    }

    /** Inside a group: {@code shownName} is the real name or the nickname the group has voted for. */
    public static UserSummaryResponse from(User user, MediaStorage storage, String shownName) {
        return new UserSummaryResponse(user.getId(), shownName, user.getDescription(), storage.avatarUrl(user));
    }
}
