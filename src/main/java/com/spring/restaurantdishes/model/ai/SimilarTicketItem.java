package com.spring.restaurantdishes.model.ai;

public record SimilarTicketItem(
        Long id,
        String ticketNo,
        String category,
        String title,
        String status,
        String resolution,
        Double score) {
}
