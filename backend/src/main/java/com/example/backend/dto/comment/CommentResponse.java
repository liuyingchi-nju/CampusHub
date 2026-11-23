package com.example.backend.dto.comment;

import java.time.LocalDateTime;
import java.util.List;

import com.example.backend.entity.Comment;

/**
 * 评价响应数据。
 *
 * @param id 评价 ID
 * @param acceptanceId 接单 ID
 * @param publisherId 评价人 ID
 * @param acceptorId 被评价人 ID
 * @param score 评分
 * @param content 内容
 * @param picturesUrl 图片地址列表
 * @param createdAt 创建时间
 */
public record CommentResponse(
        Long id,
        Long acceptanceId,
        Long publisherId,
        Long acceptorId,
        Integer score,
        String content,
        List<String> picturesUrl,
        LocalDateTime createdAt) {

    /**
     * 从评价实体构造响应。
     *
     * @param comment 评价实体
     * @return 评价响应
     */
    public static CommentResponse from(Comment comment) {
        return new CommentResponse(
                comment.getId(),
                comment.getAcceptance().getId(),
                comment.getPublisher().getId(),
                comment.getAcceptor().getId(),
                comment.getScore(),
                comment.getContent(),
                comment.getPicturesUrl(),
                comment.getCreatedAt());
    }
}
