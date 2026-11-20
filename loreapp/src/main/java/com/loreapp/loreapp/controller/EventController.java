package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.request.CreateCommentRequest;
import com.loreapp.loreapp.dto.request.CreateEventRequest;
import com.loreapp.loreapp.dto.request.SetEventMusicRequest;
import com.loreapp.loreapp.dto.response.CommentResponse;
import com.loreapp.loreapp.dto.response.EventResponse;
import com.loreapp.loreapp.service.EventService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class EventController {

    @Autowired private EventService eventService;

    @PostMapping("/groups/{groupId}/events")
    public ResponseEntity<EventResponse> createEvent(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long groupId,
            @RequestBody @Valid CreateEventRequest request) {
        return ResponseEntity.ok(eventService.createEvent(userDetails.getUsername(), groupId, request));
    }

    @GetMapping("/groups/{groupId}/events")
    public ResponseEntity<List<EventResponse>> getTimeline(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long groupId) {
        return ResponseEntity.ok(eventService.getGroupTimeline(userDetails.getUsername(), groupId));
    }

    @GetMapping("/events/{eventId}")
    public ResponseEntity<EventResponse> getEvent(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long eventId) {
        return ResponseEntity.ok(eventService.getEvent(userDetails.getUsername(), eventId));
    }

    /** Sets the event's song: only its creator, and only during the first 48 hours. */
    @PutMapping("/events/{eventId}/music")
    public ResponseEntity<EventResponse> setMusic(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long eventId,
            @RequestBody @Valid SetEventMusicRequest request) {
        return ResponseEntity.ok(eventService.setMusic(userDetails.getUsername(), eventId, request.trackId()));
    }

    @PostMapping("/events/{eventId}/comments")
    public ResponseEntity<CommentResponse> addComment(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long eventId,
            @RequestBody @Valid CreateCommentRequest request) {
        return ResponseEntity.ok(eventService.addComment(userDetails.getUsername(), eventId, request));
    }

    @GetMapping("/events/{eventId}/comments")
    public ResponseEntity<List<CommentResponse>> getComments(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long eventId) {
        return ResponseEntity.ok(eventService.getComments(userDetails.getUsername(), eventId));
    }
}
