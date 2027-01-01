package com.spring.restaurantdishes.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.Executor;

@Slf4j
@Service
public class ReviewAiAsyncService {
    private final ReviewAiAnalysisService analysisService;
    private final Executor executor;

    public ReviewAiAsyncService(ReviewAiAnalysisService analysisService,
                                @Qualifier("aiAnalysisExecutor") Executor executor) {
        this.analysisService = analysisService;
        this.executor = executor;
    }

    /** 评价创建、修改、隐藏、恢复均经此入口；异步失败由分析表持久化重试。 */
    public void analyzeAfterCommit(Long reviewId) {
        Runnable safeTask = () -> {
            try {
                executor.execute(() -> {
                    try {
                        analysisService.analyze(reviewId);
                    } catch (Exception e) {
                        log.error("评价 AI 分析任务异常, reviewId={}", reviewId, e);
                        analysisService.recordFailure(reviewId, e);
                    }
                });
            } catch (Exception e) {
                try {
                    analysisService.recordFailure(reviewId, e);
                } catch (Exception persistenceError) {
                    log.error("评价 AI 分析任务持久化失败, reviewId={}", reviewId, persistenceError);
                }
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { safeTask.run(); }
            });
        } else {
            safeTask.run();
        }
    }
}
