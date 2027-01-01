package com.spring.restaurantdishes.model.VO;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 窗口工单量与完成率（接口文档 13.3）
 */
@Data
public class WindowTicketStatVO {
    private Long windowId;
    private String windowName;
    private Long ticketCount;
    private Long completedCount;
    /** 完成率，0~1 小数（如 0.75 表示 75%） */
    private BigDecimal completionRate;
}
