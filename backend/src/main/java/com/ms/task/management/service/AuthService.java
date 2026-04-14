package com.ms.task.management.service;

import com.ms.task.management.dto.request.LoginRequest;
import com.ms.task.management.dto.request.RegisterRequest;
import com.ms.task.management.dto.response.TokenResponse;

public interface AuthService {
    TokenResponse register(RegisterRequest req);
    TokenResponse login(LoginRequest req);
}
