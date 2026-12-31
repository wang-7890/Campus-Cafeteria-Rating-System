package com.spring.restaurantdishes.model.ai;

public record KnowledgeStats(
        long docCount,
        long dishDocCount,
        long reviewDocCount,
        long ticketDocCount,
        long replyDocCount,
        String lastRebuiltAt,
        boolean rebuilding,
        String lastTaskStatus,
        String lastError) {
}
