package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.response.JoinRequestResponse;
import com.loreapp.loreapp.service.JoinRequestService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class JoinRequestController {

    @Autowired private JoinRequestService joinRequestService;

    @PostMapping("/groups/{groupId}/join-requests")
    public ResponseEntity<Void> request(@AuthenticationPrincipal UserDetails user, @PathVariable Long groupId) {
        joinRequestService.request(user.getUsername(), groupId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/groups/{groupId}/join-requests")
    public ResponseEntity<Void> cancel(@AuthenticationPrincipal UserDetails user, @PathVariable Long groupId) {
        joinRequestService.cancel(user.getUsername(), groupId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/groups/{groupId}/join-requests")
    public ResponseEntity<List<JoinRequestResponse>> list(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long groupId) {
        return ResponseEntity.ok(joinRequestService.list(user.getUsername(), groupId));
    }

    @PostMapping("/join-requests/{id}/accept")
    public ResponseEntity<Void> accept(@AuthenticationPrincipal UserDetails user, @PathVariable Long id) {
        joinRequestService.accept(user.getUsername(), id);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/join-requests/{id}/reject")
    public ResponseEntity<Void> reject(@AuthenticationPrincipal UserDetails user, @PathVariable Long id) {
        joinRequestService.reject(user.getUsername(), id);
        return ResponseEntity.ok().build();
    }
}
