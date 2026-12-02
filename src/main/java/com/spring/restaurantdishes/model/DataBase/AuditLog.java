package com.spring.restaurantdishes.model.DataBase;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * audit_log 表实体（管理员操作审计日志；只允许系统写入，不记录密码、完整 Token、AI 密钥）
 */
@Data
@Table("audit_log")
public class AuditLog {
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 操作人ID */
    private Long operatorId;
    /** 操作人昵称冗余 */
    private String operatorNickname;
    /** 操作类型，如 REVIEW_HIDE/USER_DISABLE/TICKET_CLOSE/KB_REBUILD */
    private String action;
    /** 操作对象类型 */
    private String targetType;
    /** 操作对象ID */
    private Long targetId;
    /** 操作原因或摘要 */
    private String reason;
    /** 请求追踪 ID（X-Request-Id） */
    private String requestId;
    private LocalDateTime createdAt;
}
