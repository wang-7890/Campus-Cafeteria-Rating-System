package com.spring.restaurantdishes.model.VO;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 食堂端工单统计返回对象（接口文档 13.3）
 */
@Data
public class CanteenTicketStatsVO {
    /** 各状态工单数量 */
    private Map<String, Long> statusCounts;
    /** 按问题分类的工单数量 */
    private Map<String, Long> categoryCounts;
    /** 已完成工单数量 */
    private Long completedCount;
    /** 平均受理时长（分钟） */
    private BigDecimal avgAcceptMinutes;
    /** 平均完成时长（分钟） */
    private BigDecimal avgCompleteMinutes;
    /** 复核退回次数 */
    private Long returnCount;
    /** 各窗口工单量及完成率 */
    private List<WindowTicketStatVO> windowStats;
}
