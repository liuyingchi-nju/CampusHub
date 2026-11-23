package com.example.backend.exception;

import org.springframework.http.HttpStatus;

/**
 * 可预期的业务异常。
 */
public class BusinessException extends RuntimeException {

    private final HttpStatus status;

    /**
     * 创建业务异常。
     *
     * @param status HTTP 状态
     * @param message 错误说明
     */
    public BusinessException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    /**
     * 获取对应 HTTP 状态。
     *
     * @return HTTP 状态
     */
    public HttpStatus getStatus() {
        return status;
    }
}
