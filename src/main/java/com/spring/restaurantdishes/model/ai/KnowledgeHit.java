package com.spring.restaurantdishes.model.ai;

public record KnowledgeHit(
        String sourceType,
        Long sourceId,
        String title,
        String content,
        Double score) {
}
