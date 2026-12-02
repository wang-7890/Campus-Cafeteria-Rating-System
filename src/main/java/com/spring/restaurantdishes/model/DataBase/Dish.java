package com.spring.restaurantdishes.model.DataBase;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * dish表实体类对象
 */
@Data
@Table("dish")
public class Dish {
    @Id(keyType = KeyType.Auto)
    private Long id;
    private String name;
    private String canteenName;
    private String windowName;
    /** 绑定食堂ID（历史数据允许为空，需管理员补充绑定） */
    private Long canteenId;
    /** 绑定窗口ID（历史数据允许为空，需管理员补充绑定） */
    private Long windowId;
    private String category;
    private BigDecimal price;
    private String imageUrl;
    /** 1-上架 / 0-下架（逻辑删除），上架状态与供应状态相互独立 */
    private Integer status;
    private LocalDateTime createdAt;
    private BigDecimal avgRating;
    private Long reviewCount;
    private String description;
    private LocalDateTime updatedAt;
}
