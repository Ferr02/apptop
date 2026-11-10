package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.request.SendChatMessageRequest;
import com.loreapp.loreapp.dto.response.ChatMessageResponse;
import com.loreapp.loreapp.service.ChatService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/groups/{groupId}/messages")
public class ChatController {

    @Autowired private ChatService chatService;

    @GetMapping
    public ResponseEntity<List<ChatMessageResponse>> list(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long groupId,
            @RequestParam(required = false) Long after, @RequestParam(required = false) Long before) {
        return ResponseEntity.ok(chatService.list(user.getUsername(), groupId, after, before));
    }

    @PostMapping
    public ResponseEntity<ChatMessageResponse> send(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long groupId,
            @RequestBody SendChatMessageRequest request) {
        return ResponseEntity.ok(chatService.send(user.getUsername(), groupId, request.content()));
    }
}
