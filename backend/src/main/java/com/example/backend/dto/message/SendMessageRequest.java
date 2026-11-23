package com.example.backend.dto.message;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 发送消息请求。
 *
 * @param type 消息类型：1文字，2图片
 * @param content 文字内容
 * @param pictureUrl 图片地址
 */
public record SendMessageRequest(
        @NotNull(message = "消息类型不能为空")
        @Min(value = 1, message = "消息类型不正确")
        @Max(value = 2, message = "消息类型不正确")
        Integer type,

        @Size(max = 10000, message = "文字消息不能超过 10000 个字符")
        String content,

        @Size(max = 512, message = "图片地址不能超过 512 个字符")
        String pictureUrl) {
}
