package com.spring.restaurantdishes.model.ai;

public record QaRequest(String question,String sessionId,Integer topK) {
}
