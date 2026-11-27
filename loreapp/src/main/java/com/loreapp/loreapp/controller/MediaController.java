package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.request.CreateCommentRequest;
import com.loreapp.loreapp.dto.request.SetGroupPhotoRequest;
import com.loreapp.loreapp.dto.request.SetHeartsRequest;
import com.loreapp.loreapp.dto.response.CommentResponse;
import com.loreapp.loreapp.dto.response.HeartsResponse;
import com.loreapp.loreapp.dto.response.MediaResponse;
import com.loreapp.loreapp.service.MediaService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api")
public class MediaController {

    @Autowired private MediaService mediaService;

    @GetMapping("/events/{eventId}/media")
    public ResponseEntity<List<MediaResponse>> list(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long eventId) {
        return ResponseEntity.ok(mediaService.list(user.getUsername(), eventId));
    }

    @PostMapping(value = "/events/{eventId}/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<List<MediaResponse>> upload(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long eventId,
            @RequestParam("files") List<MultipartFile> files) {
        return ResponseEntity.ok(mediaService.upload(user.getUsername(), eventId, files));
    }

    @DeleteMapping("/media/{mediaId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long mediaId) {
        mediaService.delete(user.getUsername(), mediaId);
        return ResponseEntity.noContent().build();
    }

    /** The level of the viewer's heart on a photo: 1 to 5, or 0 to take it off. */
    @PutMapping("/media/{mediaId}/hearts")
    public ResponseEntity<HeartsResponse> setHearts(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long mediaId,
            @RequestBody @Valid SetHeartsRequest request) {
        return ResponseEntity.ok(mediaService.setHearts(user.getUsername(), mediaId, request.hearts()));
    }

    /** Marks or unmarks a photo as the group photo (everybody appears). */
    @PutMapping("/media/{mediaId}/group-photo")
    public ResponseEntity<MediaResponse> setGroupPhoto(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long mediaId,
            @RequestBody @Valid SetGroupPhotoRequest request) {
        return ResponseEntity.ok(mediaService.setGroupPhoto(user.getUsername(), mediaId, request.groupPhoto()));
    }

    @GetMapping("/media/{mediaId}/comments")
    public ResponseEntity<List<CommentResponse>> comments(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long mediaId) {
        return ResponseEntity.ok(mediaService.getComments(user.getUsername(), mediaId));
    }

    @PostMapping("/media/{mediaId}/comments")
    public ResponseEntity<CommentResponse> addComment(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long mediaId,
            @RequestBody @Valid CreateCommentRequest request) {
        return ResponseEntity.ok(mediaService.addComment(user.getUsername(), mediaId, request));
    }
}
