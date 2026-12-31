package com.spring.restaurantdishes.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/** 持久化向量同步失败任务并定时补偿，避免线程池拒绝或模型异常造成永久脏数据。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeSyncFailureService {
    private final JdbcTemplate jdbcTemplate;
    private final KnowledgeService knowledgeService;

    public void recordFailure(String operation, String sourceType, Long sourceId, Throwable error) {
        try {
            jdbcTemplate.update("""
                    INSERT INTO knowledge_sync_failure
                        (operation, source_type, source_id, attempts, next_retry_at, last_error)
                    VALUES (?, ?, ?, 0, CURRENT_TIMESTAMP, ?)
                    """, operation, sourceType, sourceId, abbreviate(error));
            log.error("向量同步失败任务已持久化, operation={}, sourceType={}, sourceId={}",
                    operation, sourceType, sourceId, error);
        } catch (Exception persistenceError) {
            log.error("向量同步失败且补偿任务持久化失败, operation={}, sourceType={}, sourceId={}",
                    operation, sourceType, sourceId, persistenceError);
        }
    }

    @Scheduled(initialDelayString = "${app.ai.rag.failure-retry-delay-ms:60000}",
            fixedDelayString = "${app.ai.rag.failure-retry-delay-ms:60000}")
    public void retryFailures() {
        List<Map<String, Object>> tasks = jdbcTemplate.queryForList("""
                SELECT id, operation, source_type, source_id, attempts
                FROM knowledge_sync_failure
                WHERE next_retry_at <= CURRENT_TIMESTAMP
                ORDER BY id LIMIT 20
                """);
        for (Map<String, Object> task : tasks) {
            Long taskId = ((Number) task.get("id")).longValue();
            try {
                execute((String) task.get("operation"), (String) task.get("source_type"),
                        ((Number) task.get("source_id")).longValue());
                jdbcTemplate.update("DELETE FROM knowledge_sync_failure WHERE id = ?", taskId);
            } catch (Exception e) {
                int attempts = ((Number) task.get("attempts")).intValue() + 1;
                long delaySeconds = Math.min(300, 1L << Math.min(attempts, 8));
                jdbcTemplate.update("""
                        UPDATE knowledge_sync_failure
                        SET attempts = ?, next_retry_at = CURRENT_TIMESTAMP + (? * INTERVAL '1 second'),
                            last_error = ?
                        WHERE id = ?
                        """, attempts, delaySeconds, abbreviate(e), taskId);
            }
        }
    }

    private void execute(String operation, String sourceType, Long sourceId) {
        if ("DELETE".equals(operation)) {
            knowledgeService.deleteSource(sourceType, sourceId);
            return;
        }
        switch (sourceType) {
            case "DISH" -> knowledgeService.syncDish(sourceId);
            case "REVIEW" -> knowledgeService.syncReview(sourceId);
            case "TICKET" -> knowledgeService.syncCompletedTicket(sourceId);
            case "REPLY" -> knowledgeService.syncReply(sourceId);
            default -> throw new IllegalArgumentException("未知知识来源：" + sourceType);
        }
    }

    private String abbreviate(Throwable error) {
        String message = error == null ? "未知错误" : String.valueOf(error.getMessage());
        return message.length() <= 500 ? message : message.substring(0, 500);
    }
}
