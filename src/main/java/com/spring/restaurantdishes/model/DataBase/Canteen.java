package com.spring.restaurantdishes.model.DataBase;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * canteen 表实体（食堂）
 */
@Data
@Table("canteen")
public class Canteen {
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 食堂名称（同一校区内唯一，1~30字） */
    private String name;
    /** 位置说明（最多100字） */
    private String location;
    /** ENABLED-启用 / DISABLED-停用（停用不删除历史菜品和评价） */
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
