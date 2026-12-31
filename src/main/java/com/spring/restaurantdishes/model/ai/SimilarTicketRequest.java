package com.spring.restaurantdishes.model.ai;

public record SimilarTicketRequest(String question, String category, Integer topK) {
}
