package com.spring.restaurantdishes.model.VO;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 菜品评分趋势单日数据项（接口文档 13.1）
 */
@Data
public class DishTrendDayVO {
    private String date;
    private BigDecimal avgRating;
    private Long reviewCount;
    private BigDecimal tasteAvg;
    private BigDecimal portionAvg;
    private BigDecimal valueAvg;
}
