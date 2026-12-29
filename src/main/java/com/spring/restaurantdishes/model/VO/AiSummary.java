package com.spring.restaurantdishes.model.VO;

import lombok.Data;

import java.util.List;

@Data
public class AiSummary {
    private Long dishId;
    private String summary;
    private List<String> pros;
    private List<String> cons;
    private Long reviewCount;
    private String generatedAt;
}
