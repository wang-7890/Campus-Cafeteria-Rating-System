package com.spring.restaurantdishes.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.Executor;

/** 业务事务提交后才执行向量同步；提交或执行失败均写入持久化补偿任务。 */
@Service
@RequiredArgsConstructor
public class KnowledgeAsyncService {
    private final KnowledgeService knowledgeService;
    private final KnowledgeSyncFailureService failureService;
    @Qualifier("knowledgeExecutor")
    private final Executor knowledgeExecutor;

    public void syncDishAfterCommit(Long id) {
        afterCommit("SYNC", "DISH", id, () -> knowledgeService.syncDish(id));
    }

    public void syncReviewAfterCommit(Long id) {
        afterCommit("SYNC", "REVIEW", id, () -> knowledgeService.syncReview(id));
    }

    public void syncTicketAfterCommit(Long id) {
        afterCommit("SYNC", "TICKET", id, () -> knowledgeService.syncCompletedTicket(id));
    }

    public void syncReplyAfterCommit(Long id) {
        afterCommit("SYNC", "REPLY", id, () -> knowledgeService.syncReply(id));
    }

    public void deleteAfterCommit(String sourceType, Long id) {
        afterCommit("DELETE", sourceType, id, () -> knowledgeService.deleteSource(sourceType, id));
    }

    private void afterCommit(String operation, String type, Long id, Runnable action) {
        Runnable task = () -> {
            try {
                action.run();
            } catch (Exception e) {
                failureService.recordFailure(operation, type, id, e);
            }
        };
        Runnable safeAction = () -> {
            try {
                knowledgeExecutor.execute(task);
            } catch (Exception e) {
                // 业务事务此时已经提交，不能再向调用方抛出线程池拒绝异常。
                failureService.recordFailure(operation, type, id, e);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    safeAction.run();
                }
            });
        } else {
            safeAction.run();
        }
    }
}
