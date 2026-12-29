package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;


@Data
public class UpdateDishSupplyDTO {
    @NotNull(message = "供应状态不能为空")
    @Pattern(regexp = "AVALIBALE|SOLD_OUT")
    private String supplyStatus;
    private String supplyDate;
    @Pattern(regexp = "BREAKFAST|LUNCH|DINNER|ALL_DAY")
    private String mealPeriod;
    @NotNull(message = "供应记录版本号不能为空")
    private Long version = 0L;
}
