package com.example.backend.dto.acceptance;

import jakarta.validation.constraints.Size;

/**
 * 取消接单请求。
 *
 * @param reason 取消原因
 */
public record CancelAcceptanceRequest(
        @Size(max = 255, message = "取消原因不能超过 255 个字符") String reason) {
}
