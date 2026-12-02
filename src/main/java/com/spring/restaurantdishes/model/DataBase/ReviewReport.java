package com.spring.restaurantdishes.model.DataBase;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.spring.restaurantdishes.model.enums.reportStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * review_report 表实体（评价举报）
 */
@Data
@Table("review_report")
public class ReviewReport {
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 被举报评价ID */
    private Long reviewId;
    /** 举报人ID（身份不向被举报人、食堂或公众展示） */
    private Long reporterId;
    /** ABUSE/AD/FALSE_INFO/PRIVACY/OTHER */
    private String reasonType;
    /** 补充说明（OTHER 时必填，2~300字） */
    private String description;
    /** PENDING-待处理 / RESOLVED-已处理 / REJECTED-已驳回 */
    private reportStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
