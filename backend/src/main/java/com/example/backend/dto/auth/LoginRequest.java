package com.example.backend.dto.auth;

import jakarta.validation.constraints.NotBlank;

/**
 * 用户登录请求。
 *
 * @param phone 手机号
 * @param password 密码
 */
public record LoginRequest(
        @NotBlank(message = "手机号不能为空") String phone,
        @NotBlank(message = "密码不能为空") String password) {
}
