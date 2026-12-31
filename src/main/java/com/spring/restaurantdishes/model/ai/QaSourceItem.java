package com.spring.restaurantdishes.model.ai;

public record QaSourceItem(
        String type,Long id,String title, String snippet,Double score
) {
}
