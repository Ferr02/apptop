package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.request.MuteGroupRequest;
import com.loreapp.loreapp.dto.request.NotificationSettingsRequest;
import com.loreapp.loreapp.dto.response.NotificationSettingsResponse;
import com.loreapp.loreapp.service.NotificationSettingsService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users/me/notifications")
public class NotificationSettingsController {

    @Autowired private NotificationSettingsService settings;

    @GetMapping
    public ResponseEntity<NotificationSettingsResponse> get(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(settings.get(user.getUsername()));
    }

    @PutMapping
    public ResponseEntity<NotificationSettingsResponse> update(
            @AuthenticationPrincipal UserDetails user, @RequestBody @Valid NotificationSettingsRequest request) {
        return ResponseEntity.ok(settings.update(user.getUsername(), request));
    }

    @PutMapping("/groups/{groupId}")
    public ResponseEntity<NotificationSettingsResponse> mute(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long groupId,
            @RequestBody @Valid MuteGroupRequest request) {
        return ResponseEntity.ok(settings.mute(user.getUsername(), groupId, request.duration()));
    }
}
