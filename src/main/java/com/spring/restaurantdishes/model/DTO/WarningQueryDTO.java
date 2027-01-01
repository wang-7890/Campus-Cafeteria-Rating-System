package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class WarningQueryDTO {
    @Min(1) private Integer page = 1;
    @Min(1) @Max(50) private Integer size = 10;
    @Pattern(regexp = "DISH|WINDOW|CANTEEN", message = "预警范围不合法") private String scopeType;
    @Pattern(regexp = "TASTE|PORTION|PRICE|HYGIENE|SERVICE|QUEUE", message = "问题维度不合法") private String dimension;
    @Pattern(regexp = "OPEN|ACKNOWLEDGED|PROCESSING|RESOLVED", message = "预警状态不合法") private String status;
}
