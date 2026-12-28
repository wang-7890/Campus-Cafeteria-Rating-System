package com.spring.restaurantdishes.model.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class DishExtensionInfo {
    private Long dishId;
    private Long canteenId;
    private Long windowId;
    private String supplyStatus = "AVAILABLE";
    private BigDecimal tasteAvg;
    private BigDecimal portionAvg;
    private BigDecimal valueAvg;
    private List<String> commonTags;
 }
