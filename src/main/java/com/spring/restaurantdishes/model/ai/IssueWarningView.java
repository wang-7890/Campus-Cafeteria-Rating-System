package com.spring.restaurantdishes.model.ai;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record IssueWarningView(Long id, String scopeType, Long scopeId, String scopeName,
        String dimension, Integer recentNegativeCount, Integer recentReviewCount,
        BigDecimal recentProblemRate, Integer recentDistinctUsers, Integer baselineNegativeCount,
        Integer baselineReviewCount, BigDecimal baselineProblemRate, LocalDateTime recentStart,
        LocalDateTime recentEnd, String status, List<ReviewEvidence> evidences,
        JsonNode advice, LocalDateTime updatedAt) {
}
