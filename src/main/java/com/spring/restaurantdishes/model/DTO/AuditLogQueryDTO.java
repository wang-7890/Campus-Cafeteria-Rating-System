package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 审计日志查询参数（接口文档 14.4）
 */
@Data
public class AuditLogQueryDTO {
    @Min(1)
    private Integer page = 1;
    @Min(1)
    @Max(50)
    private Integer size = 10;
    private Long operatorId;
    @Size(max = 30)
    private String action;
    @Size(max = 30)
    private String targetType;
    @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}")
    private String startDate;
    @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}")
    private String endDate;
}
