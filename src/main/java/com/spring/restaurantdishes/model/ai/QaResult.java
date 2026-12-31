package com.spring.restaurantdishes.model.ai;

import java.util.List;

public record QaResult(
        String sessionId,
        String answer,
        List<QaSourceItem> sources,
        String generatedAt
) {
}
