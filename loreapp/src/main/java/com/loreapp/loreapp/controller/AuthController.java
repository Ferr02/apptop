package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.request.ForgotPasswordRequest;
import com.loreapp.loreapp.dto.request.LoginRequest;
import com.loreapp.loreapp.dto.request.ResetPasswordRequest;
import com.loreapp.loreapp.service.PasswordResetService;
import com.loreapp.loreapp.dto.request.RegisterRequest;
import com.loreapp.loreapp.dto.response.AuthResponse;
import com.loreapp.loreapp.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired private AuthService authService;
    @Autowired private PasswordResetService passwordResetService;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@RequestBody @Valid RegisterRequest request) {
        return ResponseEntity.ok(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody @Valid LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    // Always the same answer, whether the e-mail belongs to an account or not.
    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@RequestBody @Valid ForgotPasswordRequest request) {
        passwordResetService.request(request.email());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@RequestBody @Valid ResetPasswordRequest request) {
        passwordResetService.reset(request.email(), request.code(), request.newPassword());
        return ResponseEntity.ok().build();
    }
}
