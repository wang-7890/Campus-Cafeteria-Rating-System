package com.spring.restaurantdishes.model.ai;

public record AspectResult(String dimension, String sentiment, String evidenceText,
                           int evidenceStart, int evidenceEnd) {
}
