package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.request.ChangeEmailRequest;
import com.loreapp.loreapp.dto.request.ChangePasswordRequest;
import com.loreapp.loreapp.dto.request.ChangeUsernameRequest;
import com.loreapp.loreapp.dto.request.DeleteAccountRequest;
import com.loreapp.loreapp.dto.response.AuthResponse;
import com.loreapp.loreapp.dto.response.UserResponse;
import com.loreapp.loreapp.dto.response.UserSummaryResponse;
import com.loreapp.loreapp.service.AccountService;
import com.loreapp.loreapp.service.UserService;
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
@RequestMapping("/api/users")
public class UserController {

    @Autowired private UserService userService;
    @Autowired private AccountService accountService;

    @PutMapping("/me/username")
    public ResponseEntity<UserResponse> changeUsername(
            @AuthenticationPrincipal UserDetails userDetails, @RequestBody @Valid ChangeUsernameRequest request) {
        return ResponseEntity.ok(accountService.changeUsername(userDetails.getUsername(), request.username()));
    }

    @PutMapping("/me/email")
    public ResponseEntity<AuthResponse> changeEmail(
            @AuthenticationPrincipal UserDetails userDetails, @RequestBody @Valid ChangeEmailRequest request) {
        return ResponseEntity.ok(accountService.changeEmail(userDetails.getUsername(), request.email(), request.password()));
    }

    @PutMapping("/me/password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal UserDetails userDetails, @RequestBody @Valid ChangePasswordRequest request) {
        accountService.changePassword(userDetails.getUsername(), request.currentPassword(), request.newPassword());
        return ResponseEntity.ok().build();
    }

    // POST and not DELETE: it carries the password in the body.
    @PostMapping("/me/delete")
    public ResponseEntity<Void> deleteAccount(
            @AuthenticationPrincipal UserDetails userDetails, @RequestBody @Valid DeleteAccountRequest request) {
        accountService.delete(userDetails.getUsername(), request.password());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getMe(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(userService.getProfile(userDetails.getUsername()));
    }

    @GetMapping
    public ResponseEntity<List<UserSummaryResponse>> search(@RequestParam String search) {
        if (search.isBlank()) return ResponseEntity.ok(List.of());
        return ResponseEntity.ok(userService.search(search));
    }

    @PostMapping(value = "/me/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UserResponse> setPhoto(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(userService.setPhoto(userDetails.getUsername(), file));
    }

    @PutMapping("/me")
    public ResponseEntity<UserResponse> updateMe(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(userService.updateProfile(userDetails.getUsername(), body.get("description")));
    }
}
