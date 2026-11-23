package com.example.backend.controller;

import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend.dto.ApiResponse;

/**
 * 服务健康检查接口。
 */
@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    /**
     * 返回服务运行状态。
     *
     * @return 健康状态
     */
    @GetMapping
    public ApiResponse<Map<String, Object>> health() {
        return ApiResponse.success(Map.of(
                "status", "UP",
                "service", "CampusHub",
                "time", LocalDateTime.now()));
    }
}
