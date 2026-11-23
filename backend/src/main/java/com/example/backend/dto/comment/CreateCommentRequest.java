package com.example.backend.dto.comment;

import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 需求方评价接单者请求。
 *
 * @param score 评分
 * @param content 评价内容
 * @param picturesUrl 图片地址列表
 */
public record CreateCommentRequest(
        @NotNull(message = "评分不能为空")
        @Min(value = 1, message = "评分不能小于 1")
        @Max(value = 5, message = "评分不能大于 5")
        Integer score,

        @NotBlank(message = "评价内容不能为空")
        String content,

        List<String> picturesUrl) {
}
