package com.spring.restaurantdishes.model.ai;

public record ReviewEvidence(Long reviewId, Long dishId, String dishName, String content,
                             String dimension, String sentiment, String evidenceText,
                             Integer evidenceStart, Integer evidenceEnd, String createdAt) {
}
