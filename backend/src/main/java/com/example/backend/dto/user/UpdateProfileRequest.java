package com.example.backend.dto.user;

import jakarta.validation.constraints.Size;

/**
 * 更新当前用户资料请求。
 *
 * @param name 用户名
 * @param avatarUrl 头像地址
 * @param schoolId 学校 ID
 * @param studentId 学号
 */
public record UpdateProfileRequest(
        @Size(max = 64, message = "用户名不能超过 64 个字符") String name,
        @Size(max = 512, message = "头像地址不能超过 512 个字符") String avatarUrl,
        Long schoolId,
        @Size(max = 64, message = "学号不能超过 64 个字符") String studentId) {
}
