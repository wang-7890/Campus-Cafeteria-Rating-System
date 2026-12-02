package com.spring.restaurantdishes.model.DataBase;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * favorite 表实体（菜品收藏；收藏和取消收藏均为幂等操作）
 */
@Data
@Table("favorite")
public class Favorite {
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 用户ID */
    private Long userId;
    /** 菜品ID */
    private Long dishId;
    /** 收藏时间 */
    private LocalDateTime createdAt;
}
