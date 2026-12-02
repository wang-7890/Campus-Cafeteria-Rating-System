package com.spring.restaurantdishes.model.DataBase;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.spring.restaurantdishes.model.enums.workStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * ticket 表实体（意见工单）
 */
@Data
@Table("ticket")
public class Ticket {
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 工单编号，全局唯一，如 T202611160001 */
    private String ticketNo;
    /** 关联菜品ID */
    private Long dishId;
    /** 关联评价ID（须为本人对该菜品的评价，可空） */
    private Long reviewId;
    /** TASTE/PORTION/PRICE/QUEUE/SERVICE/OTHER */
    private String category;
    /** 工单标题（2~50字） */
    private String title;
    /** 问题描述（5~500字） */
    private String description;
    /** 工单状态，迁移规则见接口文档 11.1 状态机 */
    private workStatus status;
    /** 提交人ID */
    private Long creatorId;
    /** 负责窗口ID（取自菜品绑定窗口） */
    private Long windowId;
    /** 当前处理人ID */
    private Long assigneeId;
    /** 最近一次处理说明 */
    private String reply;
    /** 客户端请求ID，用于防止重复提交 */
    private String clientRequestId;
    /** 乐观锁版本号，状态变更必须传入并校验 */
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    /** 完成时间（COMPLETED 时写入） */
    private LocalDateTime finishedAt;
}
