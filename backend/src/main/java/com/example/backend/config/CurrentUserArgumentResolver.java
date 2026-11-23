package com.example.backend.config;

import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.example.backend.exception.BusinessException;

import org.springframework.http.HttpStatus;

/**
 * 解析 {@link CurrentUser} 标注的 Long 类型当前用户参数。
 */
@Component
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    /**
     * 判断方法参数是否为当前用户 ID。
     *
     * @param parameter 方法参数
     * @return 是否支持该参数
     */
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentUser.class)
                && Long.class.isAssignableFrom(parameter.getParameterType());
    }

    /**
     * 从认证拦截器写入的请求属性中读取当前用户 ID。
     *
     * @param parameter 方法参数
     * @param mavContainer MVC 容器
     * @param webRequest 当前请求
     * @param binderFactory 数据绑定工厂
     * @return 当前用户 ID
     */
    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest,
            WebDataBinderFactory binderFactory) {
        Object userId = webRequest.getAttribute(AuthInterceptor.CURRENT_USER_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        if (userId instanceof Long value) {
            return value;
        }
        throw new BusinessException(HttpStatus.UNAUTHORIZED, "请先登录");
    }
}
