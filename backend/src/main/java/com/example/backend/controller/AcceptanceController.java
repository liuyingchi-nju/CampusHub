package com.example.backend.controller;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend.config.CurrentUser;
import com.example.backend.dto.ApiResponse;
import com.example.backend.dto.PageResponse;
import com.example.backend.dto.acceptance.AcceptanceResponse;
import com.example.backend.dto.acceptance.CancelAcceptanceRequest;
import com.example.backend.service.AcceptanceService;

import jakarta.validation.Valid;

/**
 * 接单状态流转接口。
 */
@RestController
@RequestMapping("/api/v1/acceptances")
public class AcceptanceController {

    private final AcceptanceService acceptanceService;

    /**
     * 创建接单状态接口控制器。
     *
     * @param acceptanceService 接单服务
     */
    public AcceptanceController(AcceptanceService acceptanceService) {
        this.acceptanceService = acceptanceService;
    }

    /**
     * 分页获取当前用户作为接单者的记录。
     *
     * @param currentUserId 当前用户 ID
     * @param page 页码
     * @param size 每页数量
     * @return 接单分页数据
     */
    @GetMapping("/me")
    public ApiResponse<PageResponse<AcceptanceResponse>> mine(
            @CurrentUser Long currentUserId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "acceptedAt"));
        return ApiResponse.success(PageResponse.from(
                acceptanceService.listMine(currentUserId, pageable)));
    }

    /**
     * 分页获取当前用户发布需求收到的全部接单。
     *
     * @param currentUserId 当前用户 ID
     * @param page 页码
     * @param size 每页数量
     * @return 接单分页数据
     */
    @GetMapping("/publisher/me")
    public ApiResponse<PageResponse<AcceptanceResponse>> published(
            @CurrentUser Long currentUserId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "acceptedAt"));
        return ApiResponse.success(PageResponse.from(
                acceptanceService.listPublished(currentUserId, pageable)));
    }

    /**
     * 获取接单双方有权查看的接单详情。
     *
     * @param currentUserId 当前用户 ID
     * @param acceptanceId 接单 ID
     * @return 接单详情
     */
    @GetMapping("/{acceptanceId}")
    public ApiResponse<AcceptanceResponse> get(
            @CurrentUser Long currentUserId,
            @PathVariable Long acceptanceId) {
        return ApiResponse.success(acceptanceService.getForParticipant(currentUserId, acceptanceId));
    }

    /**
     * 需求方确认待确认接单。
     *
     * @param currentUserId 当前用户 ID
     * @param acceptanceId 接单 ID
     * @return 确认后的接单
     */
    @PatchMapping("/{acceptanceId}/confirm")
    public ApiResponse<AcceptanceResponse> confirm(
            @CurrentUser Long currentUserId,
            @PathVariable Long acceptanceId) {
        return ApiResponse.success("接单确认成功", acceptanceService.confirm(currentUserId, acceptanceId));
    }

    /**
     * 接单双方取消待确认或进行中的接单。
     *
     * @param currentUserId 当前用户 ID
     * @param acceptanceId 接单 ID
     * @param request 取消原因
     * @return 取消后的接单
     */
    @PatchMapping("/{acceptanceId}/cancel")
    public ApiResponse<AcceptanceResponse> cancel(
            @CurrentUser Long currentUserId,
            @PathVariable Long acceptanceId,
            @Valid @RequestBody(required = false) CancelAcceptanceRequest request) {
        String reason = request == null ? null : request.reason();
        return ApiResponse.success("接单已取消", acceptanceService.cancel(currentUserId, acceptanceId, reason));
    }

    /**
     * 需求方确认接单完成。
     *
     * @param currentUserId 当前用户 ID
     * @param acceptanceId 接单 ID
     * @return 完成后的接单
     */
    @PatchMapping("/{acceptanceId}/complete")
    public ApiResponse<AcceptanceResponse> complete(
            @CurrentUser Long currentUserId,
            @PathVariable Long acceptanceId) {
        return ApiResponse.success("接单已完成", acceptanceService.complete(currentUserId, acceptanceId));
    }
}
