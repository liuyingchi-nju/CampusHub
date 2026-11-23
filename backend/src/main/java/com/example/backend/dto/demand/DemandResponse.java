package com.example.backend.dto.demand;

import java.time.LocalDateTime;
import java.util.List;

import com.example.backend.entity.Demand;

/**
 * 需求响应数据。
 *
 * @param id 需求 ID
 * @param publisherId 发布者 ID
 * @param publisherName 发布者名称
 * @param status 需求状态
 * @param title 标题
 * @param content 正文
 * @param picturesUrl 图片地址列表
 * @param scheduledTime 需求进行时间
 * @param schoolId 学校 ID
 * @param category 分类
 * @param location 地点
 * @param deadline 接取截止时间
 * @param needPerson 需求人数
 * @param acceptedPerson 已占用名额
 * @param createdAt 创建时间
 * @param updatedAt 更新时间
 */
public record DemandResponse(
        Long id,
        Long publisherId,
        String publisherName,
        Integer status,
        String title,
        String content,
        List<String> picturesUrl,
        LocalDateTime scheduledTime,
        Long schoolId,
        String category,
        String location,
        LocalDateTime deadline,
        Integer needPerson,
        Integer acceptedPerson,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    /**
     * 从需求实体构造响应数据。
     *
     * @param demand 需求实体
     * @return 需求响应
     */
    public static DemandResponse from(Demand demand) {
        return new DemandResponse(
                demand.getId(),
                demand.getPublisher().getId(),
                demand.getPublisher().getName(),
                demand.getStatus(),
                demand.getTitle(),
                demand.getContent(),
                demand.getPicturesUrl(),
                demand.getScheduledTime(),
                demand.getSchoolId(),
                demand.getCategory(),
                demand.getLocation(),
                demand.getDeadline(),
                demand.getNeedPerson(),
                demand.getAcceptedPerson(),
                demand.getCreatedAt(),
                demand.getUpdatedAt());
    }
}
