package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DishDetailPage {
    @Min(1)
    private Integer page = 1;
    @Min(1)
    @Max(50)
    private Integer size = 10;
    /** 按评价标签筛选（接口文档 4.4），最大 15 字 */
    @Size(max = 15, message = "标签最大15字")
    private String tag;
    @Pattern(regexp = "latest|rating")
    private String dimension = "latest";
}
