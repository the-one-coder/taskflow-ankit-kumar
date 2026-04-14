package com.ms.task.management.mapper;

import com.ms.task.management.dto.request.RegisterRequest;
import com.ms.task.management.dto.response.UserResponse;
import com.ms.task.management.entity.UserEntity;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserEntity toEntity(RegisterRequest req, String passwordHash) {
        return UserEntity.builder()
                .name(req.getName())
                .email(req.getEmail())
                .passwordHash(passwordHash)
                .build();
    }

    public UserResponse toResponse(UserEntity entity) {
        return new UserResponse(
                entity.getId(),
                entity.getName(),
                entity.getEmail());
    }
}
