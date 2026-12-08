package com.pratamamotor.api.model;

import jakarta.validation.constraints.NotBlank;

public final class AuthModels {

    private AuthModels() {
    }

    public record LoginRequest(
            @NotBlank(message = "Username wajib diisi") String username,
            @NotBlank(message = "Password wajib diisi") String password
    ) {}

    public record UserInfo(
            int userId,
            String username,
            String fullName,
            String role,
            boolean active
    ) {}

    public record UserRecord(
            int userId,
            String username,
            String passwordHash,
            String fullName,
            String role,
            boolean active
    ) {}

    public record LoginResponse(
            String token,
            String tokenType,
            long expiresInMs,
            UserInfo user
    ) {}
}
