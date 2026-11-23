package com.example.backend.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定期处理需求截止和待确认接单过期。
 */
@Component
public class ExpiryScheduler {

    private final AcceptanceService acceptanceService;
    private final DemandService demandService;

    /**
     * 创建过期任务调度器。
     *
     * @param acceptanceService 接单服务
     * @param demandService 需求服务
     */
    public ExpiryScheduler(
            AcceptanceService acceptanceService,
            DemandService demandService) {
        this.acceptanceService = acceptanceService;
        this.demandService = demandService;
    }

    /**
     * 每分钟处理一次待确认接单和需求过期。
     */
    @Scheduled(fixedDelay = 60000)
    public void expireItems() {
        acceptanceService.expirePendingAcceptances();
        demandService.expirePastDeadlineDemands();
    }
}
