package com.spring.restaurantdishes.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.model.embedding.EmbeddingModel;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/** 将允许公开检索的业务资料同步为知识文本与 1024 维向量。 */
@Service
@RequiredArgsConstructor
public class KnowledgeService {

    private final EmbeddingModel embeddingModel;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final KnowledgeIndexService indexService;

    public void syncDish(Long dishId) {
        syncCurrentAndRebuilding(dishId, "DISH");
    }

    public void syncReview(Long reviewId) {
        syncCurrentAndRebuilding(reviewId, "REVIEW");
    }

    public void syncCompletedTicket(Long ticketId) {
        syncCurrentAndRebuilding(ticketId, "TICKET");
    }

    public void syncReply(Long replyId) {
        syncCurrentAndRebuilding(replyId, "REPLY");
    }

    private void syncCurrentAndRebuilding(Long id, String type) {
        int current = indexService.currentVersion();
        syncVersion(type, id, current);
        Integer rebuilding = indexService.rebuildingVersion();
        if (rebuilding != null && rebuilding != current) {
            syncVersion(type, id, rebuilding);
        }
    }

    private void syncVersion(String type, Long id, int version) {
        switch (type) {
            case "DISH" -> syncDish(id, version);
            case "REVIEW" -> syncReview(id, version);
            case "TICKET" -> syncCompletedTicket(id, version);
            case "REPLY" -> syncReply(id, version);
            default -> throw new IllegalArgumentException("未知知识来源：" + type);
        }
    }

    public void syncDish(Long dishId, int version) {
        Map<String, Object> row = findOne("SELECT * FROM dish WHERE id = ?", dishId);
        if (row == null) {
            deleteSourceVersion("DISH", dishId, version);
            return;
        }
        String content = "菜品：" + text(row, "name")
                + "；食堂：" + text(row, "canteen_name")
                + "；窗口：" + text(row, "window_name")
                + "；分类：" + text(row, "category")
                + "；价格：" + text(row, "price") + " 元"
                + "；状态：" + (Long.valueOf(1L).equals(number(row, "status")) ? "在售" : "下架")
                + "；介绍：" + text(row, "description")
                + "；平均评分：" + text(row, "avg_rating")
                + "；评价数：" + text(row, "review_count") + " 条。";
        upsert("DISH", dishId, text(row, "name"), content,
                Map.of("dishId", dishId, "status", number(row, "status")), version);
    }

    public void syncReview(Long reviewId, int version) {
        Map<String, Object> row = findOne("""
                SELECT r.*, d.name AS dish_name
                FROM review r JOIN dish d ON d.id = r.dish_id
                WHERE r.id = ? AND r.status = 'VISIBLE'
                """, reviewId);
        if (row == null) {
            deleteSourceVersion("REVIEW", reviewId, version);
            return;
        }
        List<String> tags = jdbcTemplate.queryForList(
                "SELECT tag FROM review_tag WHERE review_id = ? ORDER BY id", String.class, reviewId);
        String content = "菜品：" + text(row, "dish_name")
                + "；总评分：" + text(row, "rating") + " 分"
                + "；口味：" + text(row, "taste_rating") + " 分"
                + "；分量：" + text(row, "portion_rating") + " 分"
                + "；性价比：" + text(row, "value_rating") + " 分"
                + "；标签：" + String.join("、", tags)
                + "；评价：" + text(row, "content");
        upsert("REVIEW", reviewId, text(row, "dish_name") + "的学生评价", content,
                Map.of("dishId", number(row, "dish_id")), version);
    }

    public void syncCompletedTicket(Long ticketId, int version) {
        Map<String, Object> row = findOne(
                "SELECT * FROM ticket WHERE id = ? AND status = 'COMPLETED'", ticketId);
        if (row == null) {
            deleteSourceVersion("TICKET", ticketId, version);
            return;
        }
        String content = "问题分类：" + text(row, "category")
                + "；标题：" + text(row, "title")
                + "；问题描述：" + text(row, "description")
                + "；整改结果：" + text(row, "reply")
                + "；复核结论：学生确认问题已解决。";
        upsert("TICKET", ticketId, text(row, "title"), content,
                Map.of("category", text(row, "category"), "dishId", number(row, "dish_id")), version);
    }

    public void syncReply(Long replyId, int version) {
        Map<String, Object> row = findOne("""
                SELECT rr.content, rr.replier_role, r.dish_id, d.name AS dish_name
                FROM review_reply rr
                JOIN review r ON r.id = rr.review_id AND r.status = 'VISIBLE'
                JOIN dish d ON d.id = r.dish_id
                WHERE rr.id = ?
                """, replyId);
        if (row == null) {
            deleteSourceVersion("REPLY", replyId, version);
            return;
        }
        String content = "菜品：" + text(row, "dish_name")
                + "；食堂回复：" + text(row, "content");
        upsert("REPLY", replyId, text(row, "dish_name") + "的食堂回复", content,
                Map.of("dishId", number(row, "dish_id")), version);
    }

    /** 删除业务数据时清理所有版本，防止旧版本在重建切换前泄露已删除内容。 */
    public void deleteSource(String sourceType, Long sourceId) {
        jdbcTemplate.update("DELETE FROM knowledge_document WHERE source_type = ? AND source_id = ?",
                sourceType, sourceId);
    }

    public int rebuildDishes() {
        int version = indexService.currentVersion();
        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM dish ORDER BY id", Long.class);
        for (Long id : ids) {
            syncDish(id, version);
        }
        return ids.size();
    }

    private void deleteSourceVersion(String sourceType, Long sourceId, int version) {
        jdbcTemplate.update("""
                DELETE FROM knowledge_document
                WHERE source_type = ? AND source_id = ? AND index_version = ?
                """, sourceType, sourceId, version);
    }

    private void upsert(String type, Long id, String title, String content,
                        Map<String, Object> metadata, int version) {
        String hash = sha256(content);
        Integer unchanged = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM knowledge_document
                WHERE source_type = ? AND source_id = ? AND chunk_no = 0
                  AND index_version = ? AND content_hash = ?
                """, Integer.class, type, id, version, hash);
        if (unchanged != null && unchanged > 0) {
            return;
        }
        Embedding embedding = embeddingModel.embed(content).content();
        String vector = toVector(embedding.vector());
        jdbcTemplate.update("""
                INSERT INTO knowledge_document (
                    source_type, source_id, chunk_no, title, content,
                    content_hash, metadata, embedding, index_version
                ) VALUES (?, ?, 0, ?, ?, ?, ?::jsonb, CAST(? AS vector), ?)
                ON CONFLICT (source_type, source_id, chunk_no, index_version)
                DO UPDATE SET title = EXCLUDED.title,
                              content = EXCLUDED.content,
                              content_hash = EXCLUDED.content_hash,
                              metadata = EXCLUDED.metadata,
                              embedding = EXCLUDED.embedding,
                              updated_at = CURRENT_TIMESTAMP
                """, type, id, title, content, hash, toJson(metadata), vector, version);
    }

    private Map<String, Object> findOne(String sql, Object... args) {
        try {
            return jdbcTemplate.queryForMap(sql, args);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    private String toJson(Map<String, Object> metadata) {
        try {
            return objectMapper.writeValueAsString(metadata);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("知识元数据序列化失败", e);
        }
    }

    private String sha256(String content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private String toVector(float[] values) {
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            if (i > 0) builder.append(',');
            builder.append(values[i]);
        }
        return builder.append(']').toString();
    }

    private String text(Map<String, Object> row, String key) {
        Object value = row.get(key);
        return value == null ? "" : value.toString();
    }

    private Long number(Map<String, Object> row, String key) {
        Object value = row.get(key);
        return value == null ? null : ((Number) value).longValue();
    }
}
