package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.request.CastBallotRequest;
import com.loreapp.loreapp.dto.request.ProposeNicknameVoteRequest;
import com.loreapp.loreapp.dto.response.NicknameVoteResponse;
import com.loreapp.loreapp.service.NicknameVoteService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class NicknameVoteController {

    @Autowired private NicknameVoteService voteService;

    @PostMapping("/groups/{groupId}/nickname-votes")
    public ResponseEntity<NicknameVoteResponse> propose(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long groupId,
            @RequestBody @Valid ProposeNicknameVoteRequest request) {
        return ResponseEntity.ok(voteService.propose(user.getUsername(), groupId, request.nicknameId()));
    }

    @GetMapping("/groups/{groupId}/nickname-votes")
    public ResponseEntity<List<NicknameVoteResponse>> list(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long groupId) {
        return ResponseEntity.ok(voteService.list(user.getUsername(), groupId));
    }

    /** Votes waiting for me in all my groups (drives the badge on the "Perfil" tab). */
    @GetMapping("/users/me/nickname-votes")
    public ResponseEntity<List<NicknameVoteResponse>> pending(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(voteService.pendingForMe(user.getUsername()));
    }

    @PostMapping("/nickname-votes/{id}/ballot")
    public ResponseEntity<NicknameVoteResponse> vote(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long id,
            @RequestBody @Valid CastBallotRequest request) {
        return ResponseEntity.ok(voteService.vote(user.getUsername(), id, request.inFavor()));
    }
}
