package com.spring.restaurantdishes.model.VO;

import lombok.Data;

/**
 * 管理端评价分页项（接口文档 8.4）：评价字段 + 举报统计 + 审核信息
 */
@Data
public class AdminReviewItem {
    private Long id;
    private Long dishId;
    private String dishName;
    private Long userId;
    private String nickname;
    private Integer rating;
    private String content;
    private String status;
    private String auditMessage;
    private Long reportCount;
    private Long pendingReportCount;
    private String createdAt;
}
