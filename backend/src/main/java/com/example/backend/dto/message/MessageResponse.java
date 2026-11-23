package com.example.backend.dto.message;

import java.time.LocalDateTime;

import com.example.backend.domain.Statuses.MessageStatus;
import com.example.backend.entity.Message;

/**
 * 消息响应数据。
 *
 * @param id 消息 ID
 * @param conversationId 会话 ID
 * @param senderId 发送者 ID
 * @param senderName 发送者名称
 * @param type 消息类型
 * @param content 文字内容
 * @param pictureUrl 图片地址
 * @param status 消息状态
 * @param createdAt 发送时间
 */
public record MessageResponse(
        Long id,
        Long conversationId,
        Long senderId,
        String senderName,
        Integer type,
        String content,
        String pictureUrl,
        Integer status,
        LocalDateTime createdAt) {

    /**
     * 从消息实体构造响应，已撤回消息不再暴露内容。
     *
     * @param message 消息实体
     * @return 消息响应
     */
    public static MessageResponse from(Message message) {
        boolean withdrawn = MessageStatus.WITHDRAWN.code() == message.getStatus();
        return new MessageResponse(
                message.getId(),
                message.getConversation().getId(),
                message.getSender().getId(),
                message.getSender().getName(),
                message.getType(),
                withdrawn ? null : message.getContent(),
                withdrawn ? null : message.getPictureUrl(),
                message.getStatus(),
                message.getCreatedAt());
    }
}
