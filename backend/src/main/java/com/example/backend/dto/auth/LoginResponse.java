package com.example.backend.dto.auth;

import com.example.backend.dto.user.UserResponse;

/**
 * 登录成功响应。
 *
 * @param user 当前登录用户信息
 */
public record LoginResponse(UserResponse user) {
}
