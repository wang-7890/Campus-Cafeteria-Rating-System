package com.spring.restaurantdishes.model.ai;

import java.math.BigDecimal;
import java.util.List;

public record AspectOverview(long analyzedReviews, long pendingReviews, long failedReviews,
                             List<Item> dimensions) {
    public record Item(String dimension, long positive, long neutral, long negative,
                       long total, BigDecimal negativeRate) {
    }
}
