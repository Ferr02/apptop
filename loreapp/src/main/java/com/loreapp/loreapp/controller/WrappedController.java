package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.response.WrappedResponse;
import com.loreapp.loreapp.service.WrappedService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/groups/{groupId}/wrapped")
public class WrappedController {

    @Autowired private WrappedService wrappedService;

    // For now it can always be asked for. Later it can be limited to the days from the opening date.
    @GetMapping
    public ResponseEntity<WrappedResponse> wrapped(
            @AuthenticationPrincipal UserDetails user, @PathVariable Long groupId,
            @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(wrappedService.wrapped(user.getUsername(), groupId, year));
    }
}
