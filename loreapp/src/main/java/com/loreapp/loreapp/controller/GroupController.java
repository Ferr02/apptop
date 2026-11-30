package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.request.CreateGroupRequest;
import com.loreapp.loreapp.dto.response.GroupResponse;
import com.loreapp.loreapp.dto.response.GroupSearchResponse;
import com.loreapp.loreapp.dto.response.MemberResponse;
import com.loreapp.loreapp.service.GroupService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/groups")
public class GroupController {

    @Autowired private GroupService groupService;

    @PostMapping
    public ResponseEntity<GroupResponse> createGroup(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody @Valid CreateGroupRequest request) {
        return ResponseEntity.ok(groupService.createGroup(userDetails.getUsername(), request));
    }

    @GetMapping
    public ResponseEntity<List<GroupResponse>> myGroups(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(groupService.getMyGroups(userDetails.getUsername()));
    }

    @GetMapping("/search")
    public ResponseEntity<List<GroupSearchResponse>> search(
            @AuthenticationPrincipal UserDetails userDetails, @RequestParam String name) {
        if (name.isBlank()) return ResponseEntity.ok(List.of());
        return ResponseEntity.ok(groupService.searchGroups(userDetails.getUsername(), name.trim()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<GroupResponse> getGroup(
            @AuthenticationPrincipal UserDetails userDetails, @PathVariable Long id) {
        return ResponseEntity.ok(groupService.getGroup(userDetails.getUsername(), id));
    }

    @GetMapping("/{id}/members")
    public ResponseEntity<List<MemberResponse>> getMembers(
            @AuthenticationPrincipal UserDetails userDetails, @PathVariable Long id) {
        return ResponseEntity.ok(groupService.getMembers(userDetails.getUsername(), id));
    }

    @PostMapping(value = "/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<GroupResponse> setPhoto(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(groupService.setPhoto(userDetails.getUsername(), id, file));
    }

    /** The user leaves the group (their own membership only). */
    @DeleteMapping("/{id}/members/me")
    public ResponseEntity<Void> leave(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long id) {
        groupService.leave(userDetails.getUsername(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/invite")
    public ResponseEntity<Void> inviteMember(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        groupService.inviteMember(userDetails.getUsername(), id, body.get("username"));
        return ResponseEntity.ok().build();
    }
}
