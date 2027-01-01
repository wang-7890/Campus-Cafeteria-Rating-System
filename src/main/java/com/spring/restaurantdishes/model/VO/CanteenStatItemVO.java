package com.spring.restaurantdishes.model.VO;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 各食堂统计行（接口文档 13.4）
 */
@Data
public class CanteenStatItemVO {
    private Long canteenId;
    private String canteenName;
    private Long reviewCount;
    private Long ticketCount;
    private Long completedCount;
    /** 完成率，0~1 小数 */
    private BigDecimal completionRate;
}
