package com.loreapp.loreapp.config;

import com.loreapp.loreapp.service.ApiException;
import com.loreapp.loreapp.service.Messages;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Locale;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @Autowired private Messages messages;

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Map<String, String>> handleAuth(AuthenticationException e, Locale language) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", messages.get(language, "error.badCredentials")));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException e, Locale language) {
        return ResponseEntity.badRequest().body(Map.of("message", messages.get(language, "error.invalidData")));
    }

    /** The app gets the code (stable) and the text already in its language. */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, String>> handleApi(ApiException e, Locale language) {
        return ResponseEntity.badRequest()
            .body(Map.of("code", e.getCode(), "message", messages.get(language, e.getCode(), e.getArgs())));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, String>> handleRuntime(RuntimeException e) {
        return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }
}
