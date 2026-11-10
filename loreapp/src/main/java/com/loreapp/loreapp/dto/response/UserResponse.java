package com.loreapp.loreapp.dto.response;

import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.service.MediaStorage;

/** The logged-in user's own profile (the only place where the email is returned). */
public record UserResponse(Long id, String username, String email, String description, String photoUrl, String photoFullUrl) {
    public static UserResponse from(User user, MediaStorage storage) {
        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getDescription(),
            storage.avatarUrl(user), storage.avatarFullUrl(user));
    }
}
