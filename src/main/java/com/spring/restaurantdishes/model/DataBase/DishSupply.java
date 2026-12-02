package com.spring.restaurantdishes.model.DataBase;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.spring.restaurantdishes.model.enums.dishSupplyStatus;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * dish_supply 表实体（菜品供应记录；同一菜品、日期、餐段唯一一条）
 */
@Data
@Table("dish_supply")
public class DishSupply {
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 菜品ID */
    private Long dishId;
    /** 供应日期 */
    private LocalDate supplyDate;
    /** BREAKFAST/LUNCH/DINNER/ALL_DAY，默认 ALL_DAY */
    private String mealPeriod;
    /** AVAILABLE-在售 / SOLD_OUT-当日售罄（售罄不等于下架） */
    private dishSupplyStatus supplyStatus;
    /** 乐观锁版本号，防并发覆盖 */
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
