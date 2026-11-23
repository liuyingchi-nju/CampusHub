package com.example.backend.config;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.example.backend.exception.BusinessException;
import com.example.backend.service.TokenService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 校验 Bearer 令牌并把当前用户 ID 写入请求属性。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String CURRENT_USER_ATTRIBUTE = "campusHub.currentUserId";

    private final TokenService tokenService;

    /**
     * 创建认证拦截器。
     *
     * @param tokenService 令牌服务
     */
    public AuthInterceptor(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    /**
     * 在校验业务接口请求前解析访问令牌。
     *
     * @param request 当前请求
     * @param response 当前响应
     * @param handler 请求处理器
     * @return 是否继续处理
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new BusinessException(org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录");
        }
        Long userId = tokenService.verify(authorization.substring(7).trim());
        request.setAttribute(CURRENT_USER_ATTRIBUTE, userId);
        return true;
    }
}
