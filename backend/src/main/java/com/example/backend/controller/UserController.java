package com.example.backend.controller;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend.config.CurrentUser;
import com.example.backend.dto.ApiResponse;
import com.example.backend.dto.user.UpdateProfileRequest;
import com.example.backend.dto.user.UserResponse;
import com.example.backend.service.UserService;

import jakarta.validation.Valid;

/**
 * 用户资料接口。
 */
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    /**
     * 创建用户接口控制器。
     *
     * @param userService 用户服务
     */
    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * 获取当前登录用户信息。
     *
     * @param currentUserId 当前用户 ID
     * @return 当前用户信息
     */
    @GetMapping("/me")
    public ApiResponse<UserResponse> me(@CurrentUser Long currentUserId) {
        return ApiResponse.success(userService.getUser(currentUserId));
    }

    /**
     * 获取指定用户公开信息。
     *
     * @param userId 用户 ID
     * @return 用户公开信息
     */
    @GetMapping("/{userId}")
    public ApiResponse<UserResponse> getUser(@PathVariable Long userId) {
        return ApiResponse.success(userService.getUser(userId));
    }

    /**
     * 修改当前用户资料。
     *
     * @param currentUserId 当前用户 ID
     * @param request 资料修改参数
     * @return 更新后的用户信息
     */
    @PutMapping("/me")
    public ApiResponse<UserResponse> updateProfile(
            @CurrentUser Long currentUserId,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.success("资料更新成功", userService.updateProfile(currentUserId, request));
    }

    /**
     * 注销当前账号并保留历史业务数据。
     *
     * @param currentUserId 当前用户 ID
     * @return 注销结果
     */
    @DeleteMapping("/me")
    public ApiResponse<Void> cancelAccount(@CurrentUser Long currentUserId) {
        userService.cancelAccount(currentUserId);
        return ApiResponse.success("账号已注销", null);
    }
}
