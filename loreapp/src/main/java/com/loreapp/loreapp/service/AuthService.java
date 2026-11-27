package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.request.LoginRequest;
import com.loreapp.loreapp.dto.request.RegisterRequest;
import com.loreapp.loreapp.dto.response.AuthResponse;
import com.loreapp.loreapp.entity.InviteCode;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.UserRepository;
import com.loreapp.loreapp.security.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    @Autowired private UserRepository userRepository;
    @Autowired private InviteService inviteService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private AuthenticationManager authenticationManager;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        // The code goes first: without one nobody finds out which names or e-mails are taken.
        InviteCode invite = inviteService.check(request.inviteCode());
        if (userRepository.existsByEmail(request.email())) {
            throw new RuntimeException("Email ja en ús");
        }
        if (userRepository.existsByUsername(request.username())) {
            throw new RuntimeException("Nom d'usuari ja en ús");
        }
        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        userRepository.save(user);
        inviteService.use(invite, user);

        String token = jwtUtil.generateToken(user.getEmail());
        return new AuthResponse(token, user.getId(), user.getUsername(), user.getEmail());
    }

    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.email(), request.password())
        );
        User user = userRepository.findByEmail(request.email()).orElseThrow();
        String token = jwtUtil.generateToken(user.getEmail());
        return new AuthResponse(token, user.getId(), user.getUsername(), user.getEmail());
    }
}
