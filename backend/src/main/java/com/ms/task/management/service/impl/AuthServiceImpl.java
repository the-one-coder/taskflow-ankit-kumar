package com.ms.task.management.service.impl;

import com.ms.task.management.dto.request.LoginRequest;
import com.ms.task.management.dto.request.RegisterRequest;
import com.ms.task.management.dto.response.TokenResponse;
import com.ms.task.management.dto.response.UserResponse;
import com.ms.task.management.entity.UserEntity;
import com.ms.task.management.exception.ConflictException;
import com.ms.task.management.exception.UnauthorizedException;
import com.ms.task.management.mapper.UserMapper;
import com.ms.task.management.repository.UserRepository;
import com.ms.task.management.service.AuthService;
import com.ms.task.management.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository  userRepository;
    private final JwtUtil         jwtUtil;
    private final UserMapper      userMapper;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public TokenResponse register(RegisterRequest req) {
        // 1. Fast duplicate-email check — early 409 for the common case.
        //    NOTE: this is a TOCTOU pre-check, NOT the authoritative uniqueness guard.
        //    Two concurrent registrations with the same email can both pass this check
        //    before either has committed. The database UNIQUE constraint on users.email
        //    is the authoritative guard — we catch DataIntegrityViolationException below.
        if (userRepository.existsByEmail(req.getEmail())) {
            log.debug("Registration failed: email {} already in use (pre-check)", req.getEmail());
            throw new ConflictException("email already in use");
        }

        // 2. Hash password with BCrypt cost 12
        String passwordHash = passwordEncoder.encode(req.getPassword());

        // 3. Persist new user. saveAndFlush forces the INSERT immediately so that:
        //    a) The returned entity has Hibernate-populated fields (id, createdAt).
        //    b) Any constraint violation (duplicate email race) is surfaced HERE,
        //       inside the try/catch, rather than at transaction commit time where
        //       we can no longer return a clean 409 response.
        try {
            UserEntity saved = userRepository.saveAndFlush(
                    userMapper.toEntity(req, passwordHash));

            // 4. Issue JWT and return TokenResponse
            String token = jwtUtil.generateToken(saved.getId(), saved.getEmail());
            UserResponse userResponse = userMapper.toResponse(saved);
            log.info("User registered successfully. UserId: {}", saved.getId());
            return new TokenResponse(token, userResponse);

        } catch (DataIntegrityViolationException ex) {
            // Two threads raced past the existsByEmail check above; the DB constraint
            // caught the duplicate. Surface it as a clean 409 rather than a 500.
            log.warn("Registration race condition: email {} already in use (DB constraint)", req.getEmail());
            throw new ConflictException("email already in use");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest req) {
        // 1. Look up by email — generic 401 (no user-enumeration leakage)
        UserEntity user = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> {
                    log.debug("Login failed: missing or invalid email for {}", req.getEmail());
                    return new UnauthorizedException("invalid email or password");
                });

        // 2. Verify raw password against stored BCrypt hash — same generic 401 on failure
        if (!passwordEncoder.matches(req.getPassword(), user.getPasswordHash())) {
            log.debug("Login failed: password mismatch for {}", req.getEmail());
            throw new UnauthorizedException("invalid email or password");
        }

        // 3. Issue JWT and return TokenResponse
        String token = jwtUtil.generateToken(user.getId(), user.getEmail());
        log.info("User logged in successfully. UserId: {}", user.getId());
        return new TokenResponse(token, userMapper.toResponse(user));
    }
}
