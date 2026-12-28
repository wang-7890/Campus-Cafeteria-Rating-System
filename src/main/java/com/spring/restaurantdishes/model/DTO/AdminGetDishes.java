package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class AdminGetDishes {
    @NotNull(message = "页码不能为空")
    @Min(value = 1, message = "页码必须大于等于1")
    private Integer page = 1;
    @NotNull(message = "每页数量不能为空")
    @Min(value = 1, message = "每页数量必须大于等于1")
    @Max(value = 50, message = "每页最多查询50条")
    private Integer size = 10;
    private String keyword;
    private String canteenName;
    private String category;
    private Integer status;
    /** 按窗口 ID 筛选（接口文档 6.1 新增） */
    private Long windowId;
    /** 按供应状态筛选（接口文档 6.1 新增），无记录视为 AVAILABLE */
    @Pattern(regexp = "AVAILABLE|SOLD_OUT", message = "供应状态只支持AVAILABLE、SOLD_OUT")
    private String supplyStatus;
}
