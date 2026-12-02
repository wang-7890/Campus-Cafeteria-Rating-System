package com.spring.restaurantdishes.model.DataBase;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * notification 表实体（站内通知；read_at 为 NULL 表示未读）
 */
@Data
@Table("notification")
public class Notification {
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 接收人ID */
    private Long recipientId;
    /** REVIEW_REPLY/REVIEW_AUDIT/TICKET_STATUS/SYSTEM */
    private String type;
    /** 通知标题 */
    private String title;
    /** 通知内容 */
    private String content;
    /** 关联业务类型（仅用于前端跳转） */
    private String bizType;
    /** 关联业务ID（仅用于前端跳转） */
    private Long bizId;
    /** 阅读时间，NULL 表示未读 */
    private LocalDateTime readAt;
    private LocalDateTime createdAt;
}
