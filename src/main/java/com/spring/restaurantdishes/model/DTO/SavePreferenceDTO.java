package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 保存我的饮食偏好请求体（接口文档 10.5）：
 * 四字段均必填，但 maxPrice 的值可以为 null（表示不限）。
 */
@Data
public class SavePreferenceDTO {
    /** null 表示不限；非 null 时 0～999999.99，最多两位小数 */
    @DecimalMin(value = "0.00", message = "最高价格不能小于0")
    @DecimalMax(value = "999999.99", message = "最高价格不能大于999999.99")
    @Digits(integer = 6, fraction = 2, message = "最高价格最多两位小数")
    private BigDecimal maxPrice;

    @NotNull(message = "偏好分类不能为空，无偏好请传空数组")
    @Size(max = 5, message = "偏好分类最多5个")
    private List<String> preferredCategories;

    @NotNull(message = "排除分类不能为空，无排除请传空数组")
    @Size(max = 5, message = "排除分类最多5个")
    private List<String> excludedCategories;

    @NotNull(message = "口味标签不能为空，无标签请传空数组")
    @Size(max = 5, message = "口味标签最多5个")
    private List<String> tasteTags;
}
