package com.spring.restaurantdishes.model.VO;

import lombok.Data;

import java.util.List;

/**
 * 菜品评分趋势返回对象（接口文档 13.1）
 */
@Data
public class DishTrendVO {
    private Long dishId;
    private List<DishTrendDayVO> items;
}
