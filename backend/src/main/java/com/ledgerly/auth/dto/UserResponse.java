package com.ledgerly.auth.dto;

import com.ledgerly.user.User;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "The signed-in user's profile")
public record UserResponse(Long id, String email, String businessName) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getBusinessName());
    }
}
