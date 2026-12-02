package com.spring.restaurantdishes.model.DataBase;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * ticket_log 表实体（工单状态日志；只允许系统写入，不提供修改删除接口）
 */
@Data
@Table("ticket_log")
public class TicketLog {
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 工单ID */
    private Long ticketId;
    /** 变更前状态（创建时为 NULL） */
    private String fromStatus;
    /** 变更后状态 */
    private String toStatus;
    /** 操作人ID */
    private Long operatorId;
    /** 操作人角色：USER/CANTEEN/ADMIN */
    private String operatorRole;
    /** 操作说明 */
    private String comment;
    private LocalDateTime createdAt;
}
