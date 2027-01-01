package com.spring.restaurantdishes.model.VO;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审计日志分页项（接口文档 14.4）
 */
@Data
public class AuditLogVO {
    private Long id;
    private Long operatorId;
    private String operatorNickname;
    private String action;
    private String targetType;
    private Long targetId;
    private String reason;
    private String requestId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
