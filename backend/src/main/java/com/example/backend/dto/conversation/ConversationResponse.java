package com.example.backend.dto.conversation;

import java.time.LocalDateTime;
import java.util.List;

import com.example.backend.dto.message.MessageResponse;
import com.example.backend.entity.Conversation;

/**
 * 会话响应数据。
 *
 * @param id 会话 ID
 * @param type 会话类型
 * @param demandId 需求 ID
 * @param conversationKey 会话唯一键
 * @param status 会话状态
 * @param lastMessage 最后消息
 * @param lastMessageAt 最后消息时间
 * @param unreadCount 当前用户未读数
 * @param createdAt 创建时间
 * @param members 会话成员
 */
public record ConversationResponse(
        Long id,
        Integer type,
        Long demandId,
        String conversationKey,
        Integer status,
        MessageResponse lastMessage,
        LocalDateTime lastMessageAt,
        Integer unreadCount,
        LocalDateTime createdAt,
        List<ConversationMemberResponse> members) {

    /**
     * 从会话实体构造响应数据。
     *
     * @param conversation 会话实体
     * @param unreadCount 当前用户未读数
     * @param members 会话成员
     * @return 会话响应
     */
    public static ConversationResponse from(
            Conversation conversation,
            Integer unreadCount,
            List<ConversationMemberResponse> members) {
        return new ConversationResponse(
                conversation.getId(),
                conversation.getType(),
                conversation.getDemand().getId(),
                conversation.getConversationKey(),
                conversation.getStatus(),
                conversation.getLastMessage() == null
                        ? null
                        : MessageResponse.from(conversation.getLastMessage()),
                conversation.getLastMessageAt(),
                unreadCount,
                conversation.getCreatedAt(),
                members);
    }
}
