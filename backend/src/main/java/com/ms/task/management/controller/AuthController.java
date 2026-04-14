package com.ms.task.management.controller;

import com.ms.task.management.dto.request.LoginRequest;
import com.ms.task.management.dto.request.RegisterRequest;
import com.ms.task.management.dto.response.TokenResponse;
import com.ms.task.management.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.Callable;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public Callable<ResponseEntity<TokenResponse>> register(
            @Valid @RequestBody RegisterRequest req) {
        return () -> ResponseEntity.status(HttpStatus.CREATED).body(authService.register(req));
    }

    @PostMapping("/login")
    public Callable<ResponseEntity<TokenResponse>> login(
            @Valid @RequestBody LoginRequest req) {
        return () -> ResponseEntity.ok(authService.login(req));
    }
}
