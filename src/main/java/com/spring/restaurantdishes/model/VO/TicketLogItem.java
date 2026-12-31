package com.spring.restaurantdishes.model.VO;

import lombok.Data;

/**
 * 工单状态日志返回项（接口文档 11.10）
 */
@Data
public class TicketLogItem {
    private Long id;
    private String fromStatus;
    private String toStatus;
    private String operatorNickname;
    private String operatorRole;
    private String comment;
    private String createdAt;
}
