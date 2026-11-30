package com.example.backend.config;

import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.example.backend.exception.BusinessException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 校验 HTTP Session 中的登录用户，并把当前用户 ID 写入请求属性。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String CURRENT_USER_ATTRIBUTE = "campusHub.currentUserId";

    /**
     * 在校验业务接口请求前读取 HTTP Session 中的当前用户。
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
        Object sessionUserId = request.getSession(false) == null
                ? null
                : request.getSession(false).getAttribute(CURRENT_USER_ATTRIBUTE);
        if (!(sessionUserId instanceof Long userId)) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
        request.setAttribute(CURRENT_USER_ATTRIBUTE, userId);
        return true;
    }
}
