package com.spring.restaurantdishes.model.vo;

import lombok.Data;

/**
 * 我的评价扩展信息（接口文档 2.5.3，仅用于 5.4.1 新增接口，仅评价作者可查）
 */
@Data
public class MyReviewExtensionInfo {
    private Long reviewId;
    private String status;
    private String auditMessage;
}
