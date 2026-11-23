package com.example.backend.controller;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend.config.CurrentUser;
import com.example.backend.dto.ApiResponse;
import com.example.backend.dto.PageResponse;
import com.example.backend.dto.message.MessageResponse;
import com.example.backend.dto.message.SendMessageRequest;
import com.example.backend.service.MessageService;

import jakarta.validation.Valid;

/**
 * 消息发送、查询和撤回接口。
 */
@RestController
@RequestMapping("/api/v1")
public class MessageController {

    private final MessageService messageService;

    /**
     * 创建消息接口控制器。
     *
     * @param messageService 消息服务
     */
    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    /**
     * 分页获取会话消息。
     *
     * @param currentUserId 当前用户 ID
     * @param conversationId 会话 ID
     * @param page 页码
     * @param size 每页数量
     * @return 消息分页数据
     */
    @GetMapping("/conversations/{conversationId}/messages")
    public ApiResponse<PageResponse<MessageResponse>> list(
            @CurrentUser Long currentUserId,
            @PathVariable Long conversationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 100));
        return ApiResponse.success(PageResponse.from(
                messageService.list(currentUserId, conversationId, pageable)));
    }

    /**
     * 向会话发送文字或图片消息。
     *
     * @param currentUserId 当前用户 ID
     * @param conversationId 会话 ID
     * @param request 消息内容
     * @return HTTP 201 和新消息
     */
    @PostMapping("/conversations/{conversationId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MessageResponse> send(
            @CurrentUser Long currentUserId,
            @PathVariable Long conversationId,
            @Valid @RequestBody SendMessageRequest request) {
        return ApiResponse.created(messageService.send(currentUserId, conversationId, request));
    }

    /**
     * 撤回自己发送的消息。
     *
     * @param currentUserId 当前用户 ID
     * @param messageId 消息 ID
     * @return 撤回后的消息
     */
    @PatchMapping("/messages/{messageId}/withdraw")
    public ApiResponse<MessageResponse> withdraw(
            @CurrentUser Long currentUserId,
            @PathVariable Long messageId) {
        return ApiResponse.success("消息已撤回", messageService.withdraw(currentUserId, messageId));
    }
}
