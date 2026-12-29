package com.school.dto.auth;

import java.time.LocalDateTime;
import java.util.List;

/** The authenticated user, returned by GET /api/auth/me and after registration. */
public record UserInfoResponse(Long id, String username, String fullName, String email, boolean emailVerified,
                               List<String> roles,
                               LocalDateTime lastLoginAt) {
}
