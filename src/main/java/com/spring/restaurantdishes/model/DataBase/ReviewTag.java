package com.spring.restaurantdishes.model.DataBase;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.Data;

/**
 * review_tag 表实体（评价标签，一个评价最多5个）
 */
@Data
@Table("review_tag")
public class ReviewTag {
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 评价ID */
    private Long reviewId;
    /** 标签内容（1~15字） */
    private String tag;
}
