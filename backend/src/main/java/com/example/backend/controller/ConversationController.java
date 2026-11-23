package com.example.backend.controller;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend.config.CurrentUser;
import com.example.backend.dto.ApiResponse;
import com.example.backend.dto.PageResponse;
import com.example.backend.dto.conversation.ConversationMemberResponse;
import com.example.backend.dto.conversation.ConversationResponse;
import com.example.backend.service.ConversationService;

/**
 * 会话列表、详情和已读接口。
 */
@RestController
@RequestMapping("/api/v1/conversations")
public class ConversationController {

    private final ConversationService conversationService;

    /**
     * 创建会话接口控制器。
     *
     * @param conversationService 会话服务
     */
    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    /**
     * 分页获取当前用户参与的会话。
     *
     * @param currentUserId 当前用户 ID
     * @param page 页码
     * @param size 每页数量
     * @return 会话分页数据
     */
    @GetMapping
    public ApiResponse<PageResponse<ConversationResponse>> list(
            @CurrentUser Long currentUserId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 100),
                Sort.unsorted());
        return ApiResponse.success(PageResponse.from(
                conversationService.listForUser(currentUserId, pageable)));
    }

    /**
     * 获取当前用户有权访问的会话详情。
     *
     * @param currentUserId 当前用户 ID
     * @param conversationId 会话 ID
     * @return 会话详情
     */
    @GetMapping("/{conversationId}")
    public ApiResponse<ConversationResponse> get(
            @CurrentUser Long currentUserId,
            @PathVariable Long conversationId) {
        return ApiResponse.success(conversationService.getForUser(currentUserId, conversationId));
    }

    /**
     * 将当前用户在该会话中的未读消息数清零。
     *
     * @param currentUserId 当前用户 ID
     * @param conversationId 会话 ID
     * @return 更新后的成员未读信息
     */
    @PatchMapping("/{conversationId}/read")
    public ApiResponse<ConversationMemberResponse> markRead(
            @CurrentUser Long currentUserId,
            @PathVariable Long conversationId) {
        return ApiResponse.success("已标记为已读", conversationService.markRead(currentUserId, conversationId));
    }

    /**
     * 归档当前用户有权归档的会话。
     *
     * @param currentUserId 当前用户 ID
     * @param conversationId 会话 ID
     * @return 归档后的会话
     */
    @PatchMapping("/{conversationId}/archive")
    public ApiResponse<ConversationResponse> archive(
            @CurrentUser Long currentUserId,
            @PathVariable Long conversationId) {
        return ApiResponse.success("会话已归档", conversationService.archive(currentUserId, conversationId));
    }
}
