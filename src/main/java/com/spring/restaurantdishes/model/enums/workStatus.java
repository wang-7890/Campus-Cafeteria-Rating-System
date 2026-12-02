package com.spring.restaurantdishes.model.enums;

/**
 * 工单状态（接口文档 1.9、11.1 状态机）
 */
public enum workStatus {
    /** 待受理 */
    PENDING,
    /** 已受理 */
    ACCEPTED,
    /** 整改中 */
    PROCESSING,
    /** 待学生复核 */
    PENDING_REVIEW,
    /** 已完成（终态） */
    COMPLETED,
    /** 已关闭（终态，管理员强制关闭） */
    CLOSED
}
