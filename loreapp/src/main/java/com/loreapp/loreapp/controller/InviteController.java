package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.response.InviteResponse;
import com.loreapp.loreapp.service.InviteService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/invites")
public class InviteController {

    @Autowired private InviteService inviteService;

    /** Whether the app should show this user the invitations. */
    @GetMapping("/access")
    public ResponseEntity<Map<String, Boolean>> access(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(Map.of("canInvite", inviteService.canInvite(user.getUsername())));
    }

    @GetMapping
    public ResponseEntity<List<InviteResponse>> list(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(inviteService.list(user.getUsername()));
    }

    @PostMapping
    public ResponseEntity<InviteResponse> create(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(inviteService.create(user.getUsername()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> revoke(@AuthenticationPrincipal UserDetails user, @PathVariable Long id) {
        inviteService.revoke(user.getUsername(), id);
        return ResponseEntity.noContent().build();
    }
}
