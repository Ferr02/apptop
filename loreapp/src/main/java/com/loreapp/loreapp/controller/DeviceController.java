package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.request.DeviceTokenRequest;
import com.loreapp.loreapp.service.DeviceService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users/me/devices")
public class DeviceController {

    @Autowired private DeviceService deviceService;

    /** The app tells us the token of this phone, so it can receive push notifications. */
    @PostMapping
    public ResponseEntity<Void> register(
            @AuthenticationPrincipal UserDetails user, @RequestBody @Valid DeviceTokenRequest request) {
        deviceService.register(user.getUsername(), request.token());
        return ResponseEntity.noContent().build();
    }

    /** Logging out: this phone stops receiving this user's notifications. */
    @PostMapping("/unregister")
    public ResponseEntity<Void> unregister(
            @AuthenticationPrincipal UserDetails user, @RequestBody @Valid DeviceTokenRequest request) {
        deviceService.unregister(user.getUsername(), request.token());
        return ResponseEntity.noContent().build();
    }
}
