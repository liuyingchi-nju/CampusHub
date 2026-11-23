package com.example.backend.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 用户注册请求。
 *
 * @param name 用户名
 * @param phone 手机号
 * @param password 登录密码
 * @param schoolId 学校 ID
 * @param studentId 全局唯一学号
 */
public record RegisterRequest(
        @NotBlank(message = "用户名不能为空")
        @Size(max = 64, message = "用户名不能超过 64 个字符")
        String name,

        @NotBlank(message = "手机号不能为空")
        @Size(max = 20, message = "手机号不能超过 20 个字符")
        String phone,

        @NotBlank(message = "密码不能为空")
        @Size(min = 6, max = 64, message = "密码长度必须为 6 到 64 个字符")
        String password,

        Long schoolId,

        @Size(max = 64, message = "学号不能超过 64 个字符")
        String studentId) {
}
