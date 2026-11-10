package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.request.AdopteeActionRequest;
import com.loreapp.loreapp.dto.request.CastBallotRequest;
import com.loreapp.loreapp.dto.response.AdopteeResponse;
import com.loreapp.loreapp.dto.response.AdopteeVoteResponse;
import com.loreapp.loreapp.service.AdopteeService;
import com.loreapp.loreapp.service.AdopteeVoteService;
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
public class AdopteeController {

    @Autowired private AdopteeService adopteeService;
    @Autowired private AdopteeVoteService voteService;

    @GetMapping("/groups/{groupId}/adoptees")
    public ResponseEntity<List<AdopteeResponse>> list(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long groupId) {
        return ResponseEntity.ok(adopteeService.list(user.getUsername(), groupId));
    }

    /** Proposes an adoption: nothing is adopted until the group has voted yes. */
    @PostMapping(value = "/groups/{groupId}/adoptees", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AdopteeVoteResponse> propose(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long groupId,
            @RequestParam("name") String name,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "file", required = false) MultipartFile file) {
        return ResponseEntity.ok(voteService.propose(user.getUsername(), groupId, name, description, file));
    }

    @GetMapping("/groups/{groupId}/adoptee-votes")
    public ResponseEntity<List<AdopteeVoteResponse>> openVotes(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long groupId) {
        return ResponseEntity.ok(voteService.list(user.getUsername(), groupId));
    }

    @PostMapping("/adoptee-votes/{id}/ballot")
    public ResponseEntity<AdopteeVoteResponse> vote(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long id,
            @RequestBody @Valid CastBallotRequest request) {
        return ResponseEntity.ok(voteService.vote(user.getUsername(), id, request.inFavor()));
    }

    /** Adoption votes waiting for me in all my groups (feeds the badge on the "Perfil" tab). */
    @GetMapping("/users/me/adoptee-votes")
    public ResponseEntity<List<AdopteeVoteResponse>> pending(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(voteService.pendingForMe(user.getUsername()));
    }

    @PostMapping("/adoptees/{id}/actions")
    public ResponseEntity<AdopteeResponse> act(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long id,
            @RequestBody AdopteeActionRequest request) {
        return ResponseEntity.ok(adopteeService.act(user.getUsername(), id, request.type()));
    }
}
