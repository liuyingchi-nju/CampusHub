package com.example.backend.dto;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * 统一分页返回结构。
 *
 * @param content 当前页数据
 * @param page 当前页码，从 0 开始
 * @param size 每页数量
 * @param totalElements 总记录数
 * @param totalPages 总页数
 * @param first 是否首页
 * @param last 是否末页
 * @param <T> 元素类型
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last) {

    /**
     * 当分页中的元素已经是响应对象时直接转换为统一结构。
     *
     * @param source 源分页对象
     * @param <T> 元素类型
     * @return 统一分页响应
     */
    public static <T> PageResponse<T> from(Page<T> source) {
        return from(source, Function.identity());
    }

    /**
     * 将 Spring Data 分页对象转换为统一结构。
     *
     * @param source 源分页对象
     * @param mapper 元素转换函数
     * @param <S> 源元素类型
     * @param <T> 目标元素类型
     * @return 统一分页响应
     */
    public static <S, T> PageResponse<T> from(Page<S> source, Function<S, T> mapper) {
        return new PageResponse<>(
                source.getContent().stream().map(mapper).toList(),
                source.getNumber(),
                source.getSize(),
                source.getTotalElements(),
                source.getTotalPages(),
                source.isFirst(),
                source.isLast());
    }
}
