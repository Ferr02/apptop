package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.service.CommentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CommentController {

    @Autowired private CommentService commentService;

    /** Deletes a comment, of an event or of a photo: its author or the group's administrator. */
    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long commentId) {
        commentService.delete(userDetails.getUsername(), commentId);
        return ResponseEntity.noContent().build();
    }
}
