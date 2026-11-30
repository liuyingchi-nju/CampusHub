package com.example.backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend.dto.ApiResponse;
import com.example.backend.dto.auth.LoginRequest;
import com.example.backend.dto.auth.LoginResponse;
import com.example.backend.dto.auth.RegisterRequest;
import com.example.backend.dto.user.UserResponse;
import com.example.backend.config.AuthInterceptor;
import com.example.backend.service.UserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

/**
 * 注册、登录和注销接口。
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final UserService userService;

    /**
     * 创建认证接口控制器。
     *
     * @param userService 用户服务
     */
    public AuthController(UserService userService) {
        this.userService = userService;
    }

    /**
     * 注册普通用户。
     *
     * @param request 注册参数
     * @return HTTP 201 和新用户信息
     */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.created(userService.register(request));
    }

    /**
     * 使用手机号和密码登录。
     *
     * @param loginRequest 登录参数
     * @param request HTTP 请求
     * @param session 当前会话
     * @return 当前登录用户信息
     */
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(
            @Valid @RequestBody LoginRequest loginRequest,
            HttpServletRequest request,
            HttpSession session) {
        LoginResponse response = userService.login(loginRequest);
        request.changeSessionId();
        session.setAttribute(AuthInterceptor.CURRENT_USER_ATTRIBUTE, response.user().id());
        return ApiResponse.success("登录成功", response);
    }

    /**
     * 注销当前服务端会话。
     *
     * @param request HTTP 请求
     * @return 注销结果
     */
    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ApiResponse.success("已退出登录", null);
    }
}
