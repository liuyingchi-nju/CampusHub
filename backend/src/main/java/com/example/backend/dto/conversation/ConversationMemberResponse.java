package com.example.backend.dto.conversation;

import com.example.backend.entity.ConversationMember;

/**
 * 会话成员响应。
 *
 * @param userId 用户 ID
 * @param userName 用户名
 * @param role 成员角色
 * @param status 成员状态
 * @param unreadCount 未读消息数
 */
public record ConversationMemberResponse(
        Long userId,
        String userName,
        Integer role,
        Integer status,
        Integer unreadCount) {

    /**
     * 从会话成员实体构造响应。
     *
     * @param member 会话成员
     * @return 成员响应
     */
    public static ConversationMemberResponse from(ConversationMember member) {
        return from(member, true);
    }

    /**
     * 从会话成员实体构造响应，并控制是否暴露未读数。
     *
     * @param member 会话成员
     * @param includeUnreadCount 是否包含未读数
     * @return 成员响应
     */
    public static ConversationMemberResponse from(
            ConversationMember member,
            boolean includeUnreadCount) {
        return new ConversationMemberResponse(
                member.getUser().getId(),
                member.getUser().getName(),
                member.getRole(),
                member.getStatus(),
                includeUnreadCount ? member.getUnreadCount() : null);
    }
}
