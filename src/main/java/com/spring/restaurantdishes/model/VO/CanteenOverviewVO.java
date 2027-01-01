package com.spring.restaurantdishes.model.VO;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 食堂公开概览（接口文档 13.2）
 */
@Data
public class CanteenOverviewVO {
    private Long canteenId;
    private String canteenName;
    private Long dishCount;
    private BigDecimal avgRating;
    private Long reviewCount;
    private Long completedTicketCount;
    private List<String> commonTags;
}
