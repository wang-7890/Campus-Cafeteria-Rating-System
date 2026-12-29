package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 食堂端查询本窗口菜品（接口文档 9.7）：
 * 只返回授权窗口内菜品，包含已上架和已下架；status 为上下架状态（1/0）。
 */
@Data
public class CanteenDishesQuery {
    @Min(1)
    private Integer page = 1;
    @Min(1)
    @Max(50)
    private Integer size = 10;
    @Size(max = 50, message = "关键词最多50字")
    private String keyword;
    @Min(0)
    @Max(1)
    private Integer status;
    @Pattern(regexp = "AVAILABLE|SOLD_OUT", message = "供应状态只支持AVAILABLE、SOLD_OUT")
    private String supplyStatus;
}
