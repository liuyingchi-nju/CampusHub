package com.example.backend.dto.conversation;

import jakarta.validation.constraints.NotNull;

/**
 * 创建需求内私聊请求。
 *
 * @param otherUserId 另一位参与用户 ID
 */
public record CreatePrivateConversationRequest(
        @NotNull(message = "另一位用户 ID 不能为空") Long otherUserId) {
}
