package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.request.CreateNicknameRequest;
import com.loreapp.loreapp.dto.response.GroupNicknamesResponse;
import com.loreapp.loreapp.dto.response.MemberProfileResponse;
import com.loreapp.loreapp.dto.response.NicknameResponse;
import com.loreapp.loreapp.service.NicknameService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class NicknameController {

    @Autowired private NicknameService nicknameService;

    @GetMapping("/groups/{groupId}/members/{userId}")
    public ResponseEntity<MemberProfileResponse> profile(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long groupId, @PathVariable Long userId) {
        return ResponseEntity.ok(nicknameService.profile(user.getUsername(), groupId, userId));
    }

    @PostMapping("/groups/{groupId}/members/{userId}/nicknames")
    public ResponseEntity<NicknameResponse> add(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long groupId, @PathVariable Long userId,
            @RequestBody CreateNicknameRequest request) {
        return ResponseEntity.ok(nicknameService.add(user.getUsername(), groupId, userId, request.text()));
    }

    @DeleteMapping("/nicknames/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserDetails user, @PathVariable Long id) {
        nicknameService.delete(user.getUsername(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/users/me/nicknames")
    public ResponseEntity<List<GroupNicknamesResponse>> mine(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(nicknameService.mine(user.getUsername()));
    }
}
