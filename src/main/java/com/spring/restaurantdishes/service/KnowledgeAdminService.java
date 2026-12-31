package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.ai.KnowledgeRebuildResult;
import com.spring.restaurantdishes.model.ai.KnowledgeStats;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeAdminService {
    static final String REBUILD_LOCK_KEY = "canteen:rag:rebuild-lock";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DefaultRedisScript<Long> COMPARE_AND_DELETE = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0
            """, Long.class);

    private final JdbcTemplate jdbcTemplate;
    private final StringRedisTemplate redisTemplate;
    private final KnowledgeIndexService indexService;
    private final org.springframework.beans.factory.ObjectProvider<KnowledgeRebuildExecutor> rebuildExecutorProvider;

    public KnowledgeRebuildResult startRebuild() {
        String token = UUID.randomUUID().toString();
        Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent(REBUILD_LOCK_KEY, token, Duration.ofHours(2));
        if (!Boolean.TRUE.equals(acquired)) {
            List<String> running = jdbcTemplate.queryForList("""
                    SELECT TO_CHAR(started_at, 'YYYY-MM-DD HH24:MI:SS')
                    FROM knowledge_rebuild_task WHERE status = 'RUNNING'
                    ORDER BY id DESC LIMIT 1
                    """, String.class);
            if (running.isEmpty()) {
                throw new BizException("重建锁尚未过期，但没有运行中的任务，请稍后重试", 409);
            }
            return new KnowledgeRebuildResult(true, running.get(0));
        }

        Long taskId = null;
        int targetVersion = -1;
        try {
            targetVersion = nextVersion();
            taskId = jdbcTemplate.queryForObject("""
                    INSERT INTO knowledge_rebuild_task (target_version, status)
                    VALUES (?, 'RUNNING') RETURNING id
                    """, Long.class, targetVersion);
            indexService.startRebuilding(targetVersion);
            rebuildExecutorProvider.getObject().execute(taskId, targetVersion, token);
            return new KnowledgeRebuildResult(true, LocalDateTime.now().format(TIME_FORMAT));
        } catch (Exception e) {
            if (taskId != null) {
                markFailed(taskId, 0, 0, 1, e.getMessage());
            }
            if (targetVersion > 0) {
                indexService.clearRebuilding(targetVersion);
            }
            releaseLock(token);
            throw e;
        }
    }

    public KnowledgeStats stats() {
        int version = indexService.currentVersion();
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM knowledge_document WHERE index_version = ?", Long.class, version);
        Map<String, Long> counts = new java.util.HashMap<>();
        for (String type : List.of("DISH", "REVIEW", "TICKET", "REPLY")) counts.put(type, 0L);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT source_type, COUNT(*) AS count FROM knowledge_document
                WHERE index_version = ? GROUP BY source_type
                """, version);
        rows.forEach(row -> counts.put((String) row.get("source_type"), ((Number) row.get("count")).longValue()));

        String lastRebuiltAt = jdbcTemplate.queryForObject("""
                SELECT TO_CHAR(MAX(finished_at), 'YYYY-MM-DD HH24:MI:SS')
                FROM knowledge_rebuild_task WHERE status = 'SUCCESS' AND target_version = ?
                """, String.class, version);
        Map<String, Object> lastTask = jdbcTemplate.queryForList("""
                SELECT status, error_message FROM knowledge_rebuild_task
                ORDER BY id DESC LIMIT 1
                """).stream().findFirst().orElse(Map.of());
        Boolean rebuilding = jdbcTemplate.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM knowledge_rebuild_task WHERE status = 'RUNNING')",
                Boolean.class);
        return new KnowledgeStats(total == null ? 0 : total,
                counts.get("DISH"), counts.get("REVIEW"), counts.get("TICKET"), counts.get("REPLY"),
                lastRebuiltAt, Boolean.TRUE.equals(rebuilding),
                (String) lastTask.get("status"), (String) lastTask.get("error_message"));
    }

    public void markSuccess(Long taskId, int version, int total) {
        int updated = jdbcTemplate.update("""
                UPDATE knowledge_rebuild_task
                SET status = 'SUCCESS', total_count = ?, success_count = ?, failed_count = 0,
                    finished_at = CURRENT_TIMESTAMP
                WHERE id = ? AND status = 'RUNNING'
                """, total, total, taskId);
        if (updated != 1) {
            throw new IllegalStateException("重建任务状态已变化，不能切换版本");
        }
        try {
            indexService.activate(version);
        } catch (Exception e) {
            // 旧版本文档尚未清理，可以安全保持旧版本并把任务标记为失败。
            jdbcTemplate.update("""
                    UPDATE knowledge_rebuild_task
                    SET status = 'FAILED', failed_count = 1, error_message = ?, finished_at = CURRENT_TIMESTAMP
                    WHERE id = ? AND status = 'SUCCESS'
                    """, abbreviate(e.getMessage()), taskId);
            throw e;
        }
        try {
            jdbcTemplate.update("DELETE FROM knowledge_document WHERE index_version <> ?", version);
        } catch (Exception e) {
            // 新版本已经可用，旧文档只造成额外存储，不影响检索正确性。
            log.error("新版本已激活，但旧知识文档清理失败, version={}", version, e);
        }
    }

    public void markFailed(Long taskId, int total, int success, int failed, String error) {
        jdbcTemplate.update("""
                UPDATE knowledge_rebuild_task
                SET status = 'FAILED', total_count = ?, success_count = ?, failed_count = ?,
                    error_message = ?, finished_at = CURRENT_TIMESTAMP
                WHERE id = ? AND status = 'RUNNING'
                """, total, success, Math.max(1, failed), abbreviate(error), taskId);
    }

    public void releaseLock(String token) {
        redisTemplate.execute(COMPARE_AND_DELETE, List.of(REBUILD_LOCK_KEY), token);
    }

    public List<Map<String, Object>> sourceList() {
        return jdbcTemplate.queryForList("""
                SELECT 'DISH' AS source_type, id FROM dish
                UNION ALL
                SELECT 'REVIEW', id FROM review WHERE status = 'VISIBLE'
                UNION ALL
                SELECT 'TICKET', id FROM ticket WHERE status = 'COMPLETED'
                UNION ALL
                SELECT 'REPLY', rr.id FROM review_reply rr
                JOIN review r ON r.id = rr.review_id AND r.status = 'VISIBLE'
                ORDER BY source_type, id
                """);
    }

    private int nextVersion() {
        Integer version = jdbcTemplate.queryForObject("""
                SELECT GREATEST(
                    COALESCE((SELECT MAX(index_version) FROM knowledge_document), 0),
                    COALESCE((SELECT MAX(target_version) FROM knowledge_rebuild_task), 0)
                ) + 1
                """, Integer.class);
        if (version == null) throw new BizException("无法创建知识库版本", 500);
        return version;
    }

    private String abbreviate(String error) {
        if (error == null || error.isBlank()) return "未知错误";
        return error.length() <= 500 ? error : error.substring(0, 500);
    }
}
