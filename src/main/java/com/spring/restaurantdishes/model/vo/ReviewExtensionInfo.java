package com.spring.restaurantdishes.model.vo;

import lombok.Data;

import java.util.List;

/**
 * 评价扩展信息（接口文档 2.5.2，仅用于 4.4.1 新增接口）
 */
@Data
public class ReviewExtensionInfo {
    private Long reviewId;
    private Integer tasteRating;
    private Integer portionRating;
    private Integer valueRating;
    private List<String> tags;
    private Long replyCount;
}
