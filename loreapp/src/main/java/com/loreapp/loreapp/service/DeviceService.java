package com.loreapp.loreapp.service;

import com.loreapp.loreapp.entity.DeviceToken;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.DeviceTokenRepository;
import com.loreapp.loreapp.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class DeviceService {

    @Autowired private DeviceTokenRepository tokenRepository;
    @Autowired private UserService userService;
    @Autowired private UserRepository userRepository;

    /** Saves the phone's token for this user. If the token was already known, it just passes to this user. */
    @Transactional
    public void register(String email, String token) {
        User user = userService.getByEmail(email);
        // Notifications are written later, with no request around: remember the language the app is in.
        user.setLanguage(LocaleContextHolder.getLocale().getLanguage());
        userRepository.save(user);
        DeviceToken device = tokenRepository.findByToken(token).orElseGet(DeviceToken::new);
        device.setToken(token);
        device.setUser(user);
        device.setUpdatedAt(LocalDateTime.now());
        tokenRepository.save(device);
    }

    /** Only removes the token if it is this user's: nobody can silence somebody else's phone. */
    @Transactional
    public void unregister(String email, String token) {
        User user = userService.getByEmail(email);
        tokenRepository.findByToken(token)
            .filter(device -> device.getUser().getId().equals(user.getId()))
            .ifPresent(tokenRepository::delete);
    }
}
