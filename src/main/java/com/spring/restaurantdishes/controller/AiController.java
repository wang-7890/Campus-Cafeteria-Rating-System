package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.AiDraftRequest;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.AiDraft;
import com.spring.restaurantdishes.model.VO.AiRecommendResult;
import com.spring.restaurantdishes.model.VO.AiSummary;
import com.spring.restaurantdishes.model.ai.QaRequest;
import com.spring.restaurantdishes.model.ai.QaResult;
import com.spring.restaurantdishes.service.AiRateLimiter;
import com.spring.restaurantdishes.service.AiService;
import com.spring.restaurantdishes.service.RagService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class AiController {
    @Autowired
    private AiService aiService;
    @Autowired
    private RagService ragService;
    @Autowired
    private AiRateLimiter aiRateLimiter;

    @PostMapping("/reviews/ai-draft")
    public Result<AiDraft> getAiDraftReview(@Validated @RequestBody AiDraftRequest request) {
        return aiService.aiDraft(request);
    }

    @GetMapping("/dishes/{id}/ai-summary")
    public Result<AiSummary> getAiSummary(@PathVariable("id") Long id, HttpServletRequest request) {
        aiRateLimiter.checkSummaryRequest(request.getRemoteAddr());
        return aiService.aiSummary(id);
    }

    @GetMapping("/dishes/ai-recommend")
    public Result<AiRecommendResult> getAiRecommend() {
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        return aiService.AiRecommend(userId);
    }

    @PostMapping("/ai/qa")
    public Result<QaResult> qa(@RequestBody QaRequest request) {
        Map<String, Object> claims = threadLocalUtils.get();
        if (claims == null || !"USER".equals(claims.get("role"))) {
            throw new BizException("仅学生用户可以使用知识库问答", 403);
        }
        return Result.success(ragService.qa(request.question(), request.sessionId(), request.topK()));
    }
}
