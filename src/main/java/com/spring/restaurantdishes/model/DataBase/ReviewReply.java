package com.spring.restaurantdishes.model.DataBase;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * review_reply 表实体（食堂/管理员对评价的公开回复）
 */
@Data
@Table("review_reply")
public class ReviewReply {
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 评价ID */
    private Long reviewId;
    /** 回复人ID */
    private Long replierId;
    /** 回复人角色：CANTEEN/ADMIN */
    private String replierRole;
    /** 回复内容（去首尾空格后2~500字） */
    private String content;
    private LocalDateTime createdAt;
}
