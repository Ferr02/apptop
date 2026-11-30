package com.loreapp.loreapp.dto.response;

import com.loreapp.loreapp.entity.Comment;
import com.loreapp.loreapp.service.DisplayNameService;
import com.loreapp.loreapp.service.MediaStorage;
import java.time.LocalDateTime;
import java.util.Map;

public record CommentResponse(Long id, String content, String username, String userPhotoUrl, LocalDateTime createdAt,
                              boolean canDelete) {
    /** {@code names}: the group's active nicknames, from DisplayNameService.names. */
    public static CommentResponse from(Comment comment, MediaStorage storage, Map<Long, String> names,
                                       boolean canDelete) {
        return new CommentResponse(
            comment.getId(),
            comment.getContent(),
            DisplayNameService.of(comment.getUser(), names),
            storage.avatarUrl(comment.getUser()),
            comment.getCreatedAt(),
            canDelete
        );
    }
}
