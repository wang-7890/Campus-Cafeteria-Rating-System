package com.spring.restaurantdishes.model.DataBase;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * user_preference 表实体（用户饮食偏好，一人一条，user_id 为主键）
 * 三个 JSON 字段在应用层以 List<String> 读写
 */
@Data
@Table("user_preference")
public class UserPreference {
    @Id(keyType = KeyType.Auto)
    private Long userId;
    /** 最高价格，NULL 表示不限（0~999999.99） */
    private BigDecimal maxPrice;
    /** 偏好分类 JSON 数组，最多5个，每个1~20字 */
    private String preferredCategories;
    /** 排除分类 JSON 数组，最多5个，不得与偏好分类重复 */
    private String excludedCategories;
    /** 口味标签 JSON 数组，最多5个，每个1~15字 */
    private String tasteTags;
    private LocalDateTime updatedAt;
}
