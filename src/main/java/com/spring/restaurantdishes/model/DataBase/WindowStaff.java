package com.spring.restaurantdishes.model.DataBase;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * window_staff 表实体（窗口授权：食堂工作人员与窗口的多对多关系）
 */
@Data
@Table("window_staff")
public class WindowStaff {
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 窗口ID */
    private Long windowId;
    /** 食堂工作人员用户ID（role=CANTEEN） */
    private Long userId;
    /** 授权时间 */
    private LocalDateTime createdAt;
}
