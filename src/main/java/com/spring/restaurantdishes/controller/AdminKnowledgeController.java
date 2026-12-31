package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.ai.KnowledgeRebuildResult;
import com.spring.restaurantdishes.model.ai.KnowledgeStats;
import com.spring.restaurantdishes.service.KnowledgeAdminService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/knowledge")
@RequiredArgsConstructor
public class AdminKnowledgeController {
    private final KnowledgeAdminService knowledgeAdminService;

    @PostMapping("/rebuild")
    public Result<KnowledgeRebuildResult> rebuild() {
        requireAdmin();
        return new Result<>(0, "重建任务已启动", knowledgeAdminService.startRebuild());
    }

    @GetMapping("/stats")
    public Result<KnowledgeStats> stats() {
        requireAdmin();
        return Result.success(knowledgeAdminService.stats());
    }

    private void requireAdmin() {
        Map<String, Object> claims = threadLocalUtils.get();
        if (claims == null || !"ADMIN".equals(claims.get("role"))) {
            throw new BizException("无管理员权限", 403);
        }
    }
}
