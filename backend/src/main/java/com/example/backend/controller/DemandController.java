package com.example.backend.controller;

import java.util.List;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend.config.CurrentUser;
import com.example.backend.dto.ApiResponse;
import com.example.backend.dto.PageResponse;
import com.example.backend.dto.acceptance.AcceptanceResponse;
import com.example.backend.dto.conversation.ConversationResponse;
import com.example.backend.dto.conversation.CreatePrivateConversationRequest;
import com.example.backend.dto.demand.DemandRequest;
import com.example.backend.dto.demand.DemandResponse;
import com.example.backend.dto.demand.CancelDemandRequest;
import com.example.backend.service.AcceptanceService;
import com.example.backend.service.ConversationService;
import com.example.backend.service.DemandService;

import jakarta.validation.Valid;

/**
 * 需求、接单入口和需求内会话接口。
 */
@RestController
@RequestMapping("/api/v1/demands")
public class DemandController {

    private static final Set<String> DEMAND_SORT_FIELDS = Set.of("createdAt", "updatedAt", "deadline");

    private final DemandService demandService;
    private final AcceptanceService acceptanceService;
    private final ConversationService conversationService;

    /**
     * 创建需求接口控制器。
     *
     * @param demandService 需求服务
     * @param acceptanceService 接单服务
     * @param conversationService 会话服务
     */
    public DemandController(
            DemandService demandService,
            AcceptanceService acceptanceService,
            ConversationService conversationService) {
        this.demandService = demandService;
        this.acceptanceService = acceptanceService;
        this.conversationService = conversationService;
    }

    /**
     * 分页筛选需求。
     *
     * @param publisherId 发布者 ID
     * @param schoolId 学校 ID
     * @param category 分类
     * @param status 状态码
     * @param keyword 标题或正文关键词
     * @param page 页码
     * @param size 每页数量
     * @param sortBy 排序字段
     * @param direction 排序方向
     * @return 需求分页数据
     */
    @GetMapping
    public ApiResponse<PageResponse<DemandResponse>> list(
            @CurrentUser Long currentUserId,
            @RequestParam(required = false) Long publisherId,
            @RequestParam(required = false) Long schoolId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        Pageable pageable = buildPageable(page, size, sortBy, direction);
        var result = demandService.search(
                currentUserId,
                publisherId,
                schoolId,
                category,
                status,
                keyword,
                pageable);
        return ApiResponse.success(PageResponse.from(result));
    }

    /**
     * 获取需求详情。
     *
     * @param demandId 需求 ID
     * @return 需求详情
     */
    @GetMapping("/{demandId}")
    public ApiResponse<DemandResponse> get(
            @CurrentUser Long currentUserId,
            @PathVariable Long demandId) {
        return ApiResponse.success(demandService.get(currentUserId, demandId));
    }

    /**
     * 发布需求。
     *
     * @param currentUserId 当前发布者 ID
     * @param request 需求参数
     * @return HTTP 201 和新需求
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<DemandResponse> create(
            @CurrentUser Long currentUserId,
            @Valid @RequestBody DemandRequest request) {
        return ApiResponse.created(demandService.create(currentUserId, request));
    }

    /**
     * 修改尚未进入接单流程的需求。
     *
     * @param currentUserId 当前用户 ID
     * @param demandId 需求 ID
     * @param request 新需求参数
     * @return 更新后的需求
     */
    @PutMapping("/{demandId}")
    public ApiResponse<DemandResponse> update(
            @CurrentUser Long currentUserId,
            @PathVariable Long demandId,
            @Valid @RequestBody DemandRequest request) {
        return ApiResponse.success("需求更新成功", demandService.update(currentUserId, demandId, request));
    }

    /**
     * 软删除尚无接单记录的需求。
     *
     * @param currentUserId 当前用户 ID
     * @param demandId 需求 ID
     * @return 删除结果
     */
    @DeleteMapping("/{demandId}")
    public ApiResponse<Void> delete(
            @CurrentUser Long currentUserId,
            @PathVariable Long demandId) {
        demandService.delete(currentUserId, demandId);
        return ApiResponse.success("需求已删除", null);
    }

    /**
     * 将草稿需求发布为可接单状态。
     *
     * @param currentUserId 当前用户 ID
     * @param demandId 需求 ID
     * @return 已发布需求
     */
    @PatchMapping("/{demandId}/publish")
    public ApiResponse<DemandResponse> publish(
            @CurrentUser Long currentUserId,
            @PathVariable Long demandId) {
        return ApiResponse.success("需求发布成功", demandService.publish(currentUserId, demandId));
    }

    /**
     * 取消需求并终止所有待确认或进行中的接单。
     *
     * @param currentUserId 当前用户 ID
     * @param demandId 需求 ID
     * @param request 取消原因
     * @return 已取消需求
     */
    @PatchMapping("/{demandId}/cancel")
    public ApiResponse<DemandResponse> cancel(
            @CurrentUser Long currentUserId,
            @PathVariable Long demandId,
            @Valid @RequestBody(required = false) CancelDemandRequest request) {
        String reason = request == null ? null : request.reason();
        return ApiResponse.success("需求已取消", demandService.cancel(currentUserId, demandId, reason));
    }

    /**
     * 当前用户接取需求。
     *
     * @param currentUserId 当前用户 ID
     * @param demandId 需求 ID
     * @return HTTP 201 和新接单记录
     */
    @PostMapping("/{demandId}/acceptances")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AcceptanceResponse> accept(
            @CurrentUser Long currentUserId,
            @PathVariable Long demandId) {
        return ApiResponse.created(acceptanceService.accept(currentUserId, demandId));
    }

    /**
     * 需求发布者查看当前需求的全部接单。
     *
     * @param currentUserId 当前用户 ID
     * @param demandId 需求 ID
     * @return 接单列表
     */
    @GetMapping("/{demandId}/acceptances")
    public ApiResponse<List<AcceptanceResponse>> listAcceptances(
            @CurrentUser Long currentUserId,
            @PathVariable Long demandId) {
        return ApiResponse.success(acceptanceService.listByDemand(currentUserId, demandId));
    }

    /**
     * 获取当前用户参与的需求群聊。
     *
     * @param currentUserId 当前用户 ID
     * @param demandId 需求 ID
     * @return 需求群聊
     */
    @GetMapping("/{demandId}/conversations/group")
    public ApiResponse<ConversationResponse> getGroup(
            @CurrentUser Long currentUserId,
            @PathVariable Long demandId) {
        return ApiResponse.success(conversationService.getGroupForUser(currentUserId, demandId));
    }

    /**
     * 创建或获取当前用户与另一位需求参与者的私聊。
     *
     * @param currentUserId 当前用户 ID
     * @param demandId 需求 ID
     * @param request 另一位用户参数
     * @return 私聊会话
     */
    @PostMapping("/{demandId}/conversations/private")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ConversationResponse> createPrivate(
            @CurrentUser Long currentUserId,
            @PathVariable Long demandId,
            @Valid @RequestBody CreatePrivateConversationRequest request) {
        return ApiResponse.created(conversationService.createOrGetPrivate(
                currentUserId,
                demandId,
                request.otherUserId()));
    }

    /**
     * 构造受控分页和排序参数。
     *
     * @param page 页码
     * @param size 每页数量
     * @param sortBy 排序字段
     * @param direction 排序方向
     * @return 分页参数
     */
    private Pageable buildPageable(int page, int size, String sortBy, String direction) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        String safeSort = DEMAND_SORT_FIELDS.contains(sortBy) ? sortBy : "createdAt";
        Sort.Direction safeDirection = "asc".equalsIgnoreCase(direction)
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        return PageRequest.of(safePage, safeSize, Sort.by(safeDirection, safeSort));
    }
}
