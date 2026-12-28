package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.model.vo.AiDraft;
import com.spring.restaurantdishes.model.vo.AiRecommendResult;
import com.spring.restaurantdishes.model.vo.AiSummary;
import com.spring.restaurantdishes.model.DTO.AiDraftRequest;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.service.AiService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class AiController {
    @Autowired
    private AiService aiService;

    @PostMapping("/reviews/ai-draft")
    public Result<AiDraft> getAiDraftReview(@Validated @RequestBody AiDraftRequest request) {
        return aiService.aiDraft(request);
    }

    @GetMapping("/dishes/{id}/ai-summary")
    public Result<AiSummary> getAiSummary(@PathVariable("id") Long id) {
        return aiService.aiSummary(id);
    }

    @GetMapping("/dishes/ai-recommend")
    public Result<AiRecommendResult> getAiRecommend() {
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        return aiService.AiRecommend(userId);
    }
}
