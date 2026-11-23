package com.example.backend.dto;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 统一 API 返回结构。
 *
 * @param <T> 业务数据类型
 * @param success 请求是否成功
 * @param code HTTP 状态码
 * @param message 结果说明
 * @param data 业务数据
 * @param timestamp 服务端响应时间
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        boolean success,
        int code,
        String message,
        T data,
        LocalDateTime timestamp) {

    /**
     * 构造成功响应。
     *
     * @param data 业务数据
     * @param <T> 业务数据类型
     * @return 统一成功响应
     */
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(true, 200, "操作成功", data, LocalDateTime.now());
    }

    /**
     * 构造带自定义提示的成功响应。
     *
     * @param message 提示信息
     * @param data 业务数据
     * @param <T> 业务数据类型
     * @return 统一成功响应
     */
    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, 200, message, data, LocalDateTime.now());
    }

    /**
     * 构造资源创建成功响应。
     *
     * @param data 新资源数据
     * @param <T> 业务数据类型
     * @return HTTP 201 对应响应
     */
    public static <T> ApiResponse<T> created(T data) {
        return new ApiResponse<>(true, 201, "创建成功", data, LocalDateTime.now());
    }

    /**
     * 构造错误响应。
     *
     * @param code HTTP 状态码
     * @param message 错误说明
     * @return 统一错误响应
     */
    public static ApiResponse<Void> error(int code, String message) {
        return new ApiResponse<>(false, code, message, null, LocalDateTime.now());
    }
}
