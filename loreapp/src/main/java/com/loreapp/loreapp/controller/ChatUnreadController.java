package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.response.ChatUnreadResponse;
import com.loreapp.loreapp.service.ChatService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users/me")
public class ChatUnreadController {

    @Autowired private ChatService chatService;

    /** Unread chat messages per group (only groups that have some): feeds the badge on the chat button. */
    @GetMapping("/chat-unread")
    public ResponseEntity<List<ChatUnreadResponse>> unread(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(chatService.unread(user.getUsername()));
    }
}
