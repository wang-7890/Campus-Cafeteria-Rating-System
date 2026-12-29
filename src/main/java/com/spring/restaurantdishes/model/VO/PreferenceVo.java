package com.spring.restaurantdishes.model.VO;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 我的饮食偏好返回对象（接口文档 10.4）：
 * 从未设置时 maxPrice = null，三个数组为空数组 []。
 */
@Data
public class PreferenceVo {
    private BigDecimal maxPrice;
    private List<String> preferredCategories = new ArrayList<>();
    private List<String> excludedCategories = new ArrayList<>();
    private List<String> tasteTags = new ArrayList<>();
}
