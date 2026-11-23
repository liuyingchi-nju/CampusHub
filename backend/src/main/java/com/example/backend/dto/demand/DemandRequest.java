package com.example.backend.dto.demand;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 创建或修改需求请求。
 *
 * @param title 标题
 * @param content 正文
 * @param picturesUrl 图片地址列表
 * @param scheduledTime 需求进行时间
 * @param schoolId 学校 ID
 * @param category 分类
 * @param location 地点
 * @param deadline 接取截止时间
 * @param needPerson 需求人数
 * @param publishImmediately 是否创建后立即发布，不传时默认为 true
 */
public record DemandRequest(
        @NotBlank(message = "需求标题不能为空")
        @Size(max = 120, message = "需求标题不能超过 120 个字符")
        String title,

        @NotBlank(message = "需求正文不能为空")
        String content,

        List<String> picturesUrl,

        LocalDateTime scheduledTime,

        @NotNull(message = "学校 ID 不能为空")
        Long schoolId,

        @NotBlank(message = "需求分类不能为空")
        @Size(max = 32, message = "需求分类不能超过 32 个字符")
        String category,

        @Size(max = 255, message = "地点不能超过 255 个字符")
        String location,

        LocalDateTime deadline,

        @NotNull(message = "需求人数不能为空")
        @Min(value = 1, message = "需求人数至少为 1")
        Integer needPerson,

        Boolean publishImmediately) {
}
