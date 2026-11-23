package com.example.backend.dto.user;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.example.backend.entity.User;

/**
 * 用户公开信息。
 *
 * @param id 用户 ID
 * @param name 用户名
 * @param phone 手机号
 * @param schoolId 学校 ID
 * @param studentId 学号
 * @param creditScore 信用分
 * @param ratingAvg 平均评分
 * @param avatarUrl 头像地址
 * @param status 账号状态
 * @param createdAt 注册时间
 */
public record UserResponse(
        Long id,
        String name,
        String phone,
        Long schoolId,
        String studentId,
        Integer creditScore,
        BigDecimal ratingAvg,
        String avatarUrl,
        Integer status,
        LocalDateTime createdAt) {

    /**
     * 从用户实体构造公开信息。
     *
     * @param user 用户实体
     * @return 用户公开信息
     */
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getPhone(),
                user.getSchoolId(),
                user.getStudentId(),
                user.getCreditScore(),
                user.getRatingAvg(),
                user.getAvatarUrl(),
                user.getStatus(),
                user.getCreatedAt());
    }
}
