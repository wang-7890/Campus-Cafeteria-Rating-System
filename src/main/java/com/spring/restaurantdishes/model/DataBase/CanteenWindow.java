package com.spring.restaurantdishes.model.DataBase;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * canteen_window 表实体（食堂窗口；window 是 PostgreSQL 8 保留字，表名加前缀）
 */
@Data
@Table("canteen_window")
public class CanteenWindow {
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 所属食堂ID */
    private Long canteenId;
    /** 窗口名称（同一食堂内唯一，1~50 字） */
    private String name;
    /** ENABLED-启用 / DISABLED-停用 */
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
