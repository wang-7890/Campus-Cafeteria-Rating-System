package com.spring.restaurantdishes.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeRebuildExecutor {
    private final KnowledgeService knowledgeService;
    private final KnowledgeAdminService adminService;
    private final KnowledgeIndexService indexService;

    @Async("knowledgeExecutor")
    public void execute(Long taskId, int targetVersion, String lockToken) {
        List<Map<String, Object>> sources = List.of();
        int success = 0;
        try {
            sources = adminService.sourceList();
            for (Map<String, Object> source : sources) {
                String type = (String) source.get("source_type");
                Long id = ((Number) source.get("id")).longValue();
                switch (type) {
                    case "DISH" -> knowledgeService.syncDish(id, targetVersion);
                    case "REVIEW" -> knowledgeService.syncReview(id, targetVersion);
                    case "TICKET" -> knowledgeService.syncCompletedTicket(id, targetVersion);
                    case "REPLY" -> knowledgeService.syncReply(id, targetVersion);
                    default -> throw new IllegalArgumentException("未知知识来源：" + type);
                }
                success++;
            }
            adminService.markSuccess(taskId, targetVersion, sources.size());
        } catch (Exception e) {
            log.error("知识库重建失败, taskId={}, targetVersion={}", taskId, targetVersion, e);
            adminService.markFailed(taskId, sources.size(), success,
                    sources.size() - success, e.getMessage());
        } finally {
            indexService.clearRebuilding(targetVersion);
            adminService.releaseLock(lockToken);
        }
    }
}
