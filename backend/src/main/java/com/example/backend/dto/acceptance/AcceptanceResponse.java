package com.example.backend.dto.acceptance;

import java.time.LocalDateTime;

import com.example.backend.entity.Acceptance;

/**
 * 接单响应数据。
 *
 * @param id 接单 ID
 * @param demandId 需求 ID
 * @param publisherId 需求方 ID
 * @param acceptorId 接单者 ID
 * @param acceptorName 接单者名称
 * @param status 接单状态
 * @param acceptedAt 接单时间
 * @param confirmedAt 确认时间
 * @param completedAt 完成时间
 * @param cancelledBy 取消人 ID
 * @param cancelledAt 取消时间
 * @param cancelReason 取消原因
 */
public record AcceptanceResponse(
        Long id,
        Long demandId,
        Long publisherId,
        Long acceptorId,
        String acceptorName,
        Integer status,
        LocalDateTime acceptedAt,
        LocalDateTime confirmedAt,
        LocalDateTime completedAt,
        Long cancelledBy,
        LocalDateTime cancelledAt,
        String cancelReason) {

    /**
     * 从接单实体构造响应数据。
     *
     * @param acceptance 接单实体
     * @return 接单响应
     */
    public static AcceptanceResponse from(Acceptance acceptance) {
        return new AcceptanceResponse(
                acceptance.getId(),
                acceptance.getDemand().getId(),
                acceptance.getDemand().getPublisher().getId(),
                acceptance.getAcceptor().getId(),
                acceptance.getAcceptor().getName(),
                acceptance.getStatus(),
                acceptance.getAcceptedAt(),
                acceptance.getConfirmedAt(),
                acceptance.getCompletedAt(),
                acceptance.getCancelledBy() == null ? null : acceptance.getCancelledBy().getId(),
                acceptance.getCancelledAt(),
                acceptance.getCancelReason());
    }
}
