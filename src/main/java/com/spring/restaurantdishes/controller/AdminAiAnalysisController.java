package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.WarningQueryDTO;
import com.spring.restaurantdishes.model.DTO.WarningStatusDTO;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.ai.AspectOverview;
import com.spring.restaurantdishes.model.ai.IssueWarningView;
import com.spring.restaurantdishes.service.IssueWarningService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/ai-analysis")
@RequiredArgsConstructor
public class AdminAiAnalysisController {
    private final IssueWarningService warningService;

    @GetMapping("/overview")
    public Result<AspectOverview> overview() {
        requireAdmin();
        return Result.success(warningService.overview());
    }

    @PostMapping("/warnings/refresh")
    public Result<Void> refresh() {
        requireAdmin();
        warningService.refreshAll();
        return Result.successMessage("统计预警已刷新");
    }

    @GetMapping("/warnings")
    public Result<PageBean<IssueWarningView>> warnings(@Valid WarningQueryDTO query) {
        requireAdmin();
        return Result.success(warningService.page(query));
    }

    @GetMapping("/warnings/{id}")
    public Result<IssueWarningView> detail(@PathVariable Long id) {
        requireAdmin();
        return Result.success(warningService.detail(id));
    }

    @PostMapping("/warnings/{id}/advice")
    public Result<IssueWarningView> advice(@PathVariable Long id) {
        requireAdmin();
        Map<String,Object> claims = threadLocalUtils.get();
        Object adminId = claims.get("userId");
        return Result.success(warningService.generateAdvice(id, String.valueOf(adminId)));
    }

    @PatchMapping("/warnings/{id}/status")
    public Result<Void> status(@PathVariable Long id, @Valid @RequestBody WarningStatusDTO request) {
        requireAdmin();
        warningService.updateStatus(id, request.getStatus());
        return Result.successMessage("预警状态已更新");
    }

    private void requireAdmin() {
        Map<String,Object> claims=threadLocalUtils.get();
        if(claims==null||!"ADMIN".equals(claims.get("role")))throw new BizException("无管理员权限",403);
    }
}
