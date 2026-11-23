package com.example.backend.controller;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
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
import com.example.backend.dto.comment.CommentResponse;
import com.example.backend.dto.comment.CreateCommentRequest;
import com.example.backend.service.CommentService;

import jakarta.validation.Valid;

/**
 * 单向评价接口。
 */
@RestController
@RequestMapping("/api/v1")
public class CommentController {

    private final CommentService commentService;

    /**
     * 创建评价接口控制器。
     *
     * @param commentService 评价服务
     */
    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    /**
     * 需求方评价已完成的接单者。
     *
     * @param currentUserId 当前用户 ID
     * @param acceptanceId 接单 ID
     * @param request 评价内容
     * @return HTTP 201 和新评价
     */
    @PostMapping("/acceptances/{acceptanceId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CommentResponse> create(
            @CurrentUser Long currentUserId,
            @PathVariable Long acceptanceId,
            @Valid @RequestBody CreateCommentRequest request) {
        return ApiResponse.created(commentService.create(currentUserId, acceptanceId, request));
    }

    /**
     * 分页获取用户收到的评价。
     *
     * @param userId 被评价者 ID
     * @param page 页码
     * @param size 每页数量
     * @return 评价分页数据
     */
    @GetMapping("/users/{userId}/comments")
    public ApiResponse<PageResponse<CommentResponse>> listReceived(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return ApiResponse.success(PageResponse.from(
                commentService.listReceived(userId, pageable)));
    }

    /**
     * 获取单条评价。
     *
     * @param commentId 评价 ID
     * @return 评价详情
     */
    @GetMapping("/comments/{commentId}")
    public ApiResponse<CommentResponse> get(@PathVariable Long commentId) {
        return ApiResponse.success(commentService.get(commentId));
    }
}
