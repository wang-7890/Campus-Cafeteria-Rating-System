package com.spring.restaurantdishes.model.VO;

import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 管理员全局统计返回对象（接口文档 13.4）
 */
@Data
public class AdminStatsOverviewVO {
    private Long enabledUserCount;
    private Long disabledUserCount;
    private Long onSaleDishCount;
    private Long offSaleDishCount;
    /** 当日处于售罄状态的菜品数（去重） */
    private Long soldOutDishCount;
    /** 时间范围内新增的有效评价数（无日期筛选则为全部有效评价数） */
    private Long newReviewCount;
    /** 当前隐藏评价数 */
    private Long hiddenReviewCount;
    private Long pendingReportCount;
    /** 各状态工单数（时间范围内创建） */
    private Map<String, Long> ticketStatusCounts;
    /** 平均完成时长（分钟，按首次 COMPLETED 日志计算） */
    private BigDecimal avgCompleteMinutes;
    /** 复核退回率 = 复核退回次数 / 复核结果总次数（0~1 小数） */
    private BigDecimal reviewReturnRate;
    private java.util.List<CanteenStatItemVO> canteenStats;
}
