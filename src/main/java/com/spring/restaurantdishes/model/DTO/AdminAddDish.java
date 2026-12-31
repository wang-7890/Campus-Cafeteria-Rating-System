package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class AdminAddDish {
    @NotBlank(message = "菜品名称不能为空")
    @Size(min = 1, max = 50)
    private String name;
    @NotBlank(message = "食堂名称不能为空")
    @Size(min = 1, max = 30)
    private String canteenName;
    @NotBlank(message = "窗口名称不能为空")
    @Size(min = 1, max = 50)
    private String windowName;
    @NotBlank(message = "分类不能为空")
    @Size(min = 1, max = 20)
    private String category;
    @NotNull(message = "价格不能为空")
    @DecimalMin(value = "0.00", inclusive = true, message = "价格不能小于0")
    @DecimalMax(value = "999999.99", inclusive = true, message = "价格不能大于 999999.99")
    @Digits(integer = 6, fraction = 2, message = "最多两位小数，且不超过 999999.99")
    private BigDecimal price;
    @NotBlank(message = "菜品介绍不能为空")
    @Size(max = 500)
    private String description;
    @NotBlank(message = "图片不能为空")
    @Size(max = 255)
    private String imgUrl;
    @NotNull(message = "菜品状态不能为空")
    @Min(value = 0, message = "菜品状态只能为0或1")
    @Max(value = 1, message = "菜品状态只能为0或1")
    private Integer status = 1;
    /** 食堂 ID，传入后必须与 canteenName 对应（接口文档 6.2/6.3 新增，可选） */
    private Long canteenId;
    /** 窗口 ID，传入后必须属于目标食堂（可选） */
    private Long windowId;
    /** 当日供应状态（可选，默认 AVAILABLE；传 SOLD_OUT 写入当日 ALL_DAY 售罄记录） */
    @Pattern(regexp = "AVAILABLE|SOLD_OUT", message = "供应状态只支持AVAILABLE、SOLD_OUT")
    private String supplyStatus;
}
