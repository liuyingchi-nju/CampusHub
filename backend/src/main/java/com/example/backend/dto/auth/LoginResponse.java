package com.example.backend.dto.auth;

import java.time.LocalDateTime;

import com.example.backend.dto.user.UserResponse;

/**
 * 登录成功响应。
 *
 * @param token 访问令牌
 * @param expiresAt 令牌过期时间
 * @param user 用户信息
 */
public record LoginResponse(String token, LocalDateTime expiresAt, UserResponse user) {
}
