package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.request.CreateCommentRequest;
import com.loreapp.loreapp.dto.request.CreateEventRequest;
import com.loreapp.loreapp.dto.request.UpdateEventRequest;
import com.loreapp.loreapp.dto.request.SetAttendanceRequest;
import com.loreapp.loreapp.dto.request.TestRemindersRequest;
import com.loreapp.loreapp.dto.response.TestRemindersResponse;
import com.loreapp.loreapp.service.PlanReminderService;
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
    @Autowired private PlanReminderService planReminders;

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

    /** Changes an event: its creator or the group administrator. */
    @PutMapping("/events/{eventId}")
    public ResponseEntity<EventResponse> updateEvent(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long eventId,
            @RequestBody @Valid UpdateEventRequest request) {
        return ResponseEntity.ok(eventService.updateEvent(userDetails.getUsername(), eventId, request));
    }

    /** Deletes an event with everything in it: its creator or the group administrator. */
    @DeleteMapping("/events/{eventId}")
    public ResponseEntity<Void> deleteEvent(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long eventId) {
        eventService.deleteEvent(userDetails.getUsername(), eventId);
        return ResponseEntity.noContent().build();
    }

    /** Sets the event's song: only its creator, not while it is a plan, and only during the 48 hours from its day. */
    @PutMapping("/events/{eventId}/music")
    public ResponseEntity<EventResponse> setMusic(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long eventId,
            @RequestBody @Valid SetEventMusicRequest request) {
        return ResponseEntity.ok(eventService.setMusic(userDetails.getUsername(), eventId, request.trackId()));
    }

    /** The viewer marks or unmarks themselves as a participant ({"going": true|false}), until the day of the event. */
    @PutMapping("/events/{eventId}/attendance")
    public ResponseEntity<EventResponse> setAttendance(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long eventId,
            @RequestBody @Valid SetAttendanceRequest request) {
        return ResponseEntity.ok(eventService.setAttendance(userDetails.getUsername(), eventId, request.going()));
    }

    /** Development only (plan.test-endpoints): a group administrator sends the plan reminders right now, to try them. */
    @PostMapping("/events/{eventId}/test-reminders")
    public ResponseEntity<TestRemindersResponse> testReminders(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long eventId,
            @RequestBody @Valid TestRemindersRequest request) {
        return ResponseEntity.ok(planReminders.test(userDetails.getUsername(), eventId, request.stage()));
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
