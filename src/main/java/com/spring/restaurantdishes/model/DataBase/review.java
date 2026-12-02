package com.spring.restaurantdishes.model.DataBase;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.spring.restaurantdishes.model.enums.reviewStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Table("review")
public class review {
    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long dishId;
    private Long userId;
    private Integer rating;
    private String content;
    /** 口味评分（1~5，可空） */
    private Integer tasteRating;
    /** 分量评分（1~5，可空） */
    private Integer portionRating;
    /** 性价比评分（1~5，可空） */
    private Integer valueRating;
    /** 公开状态：VISIBLE/HIDDEN，隐藏不参与公开列表、统计、热门榜和 AI 输入 */
    private reviewStatus status;
    /** 被管理员隐藏时的简要审核原因 */
    private String auditMessage;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
