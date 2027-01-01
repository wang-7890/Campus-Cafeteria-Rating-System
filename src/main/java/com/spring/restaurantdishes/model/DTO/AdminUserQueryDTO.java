package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员分页查询用户参数（接口文档 14.1）
 */
@Data
public class AdminUserQueryDTO {
    @Min(1)
    private Integer page = 1;
    @Min(1)
    @Max(50)
    private Integer size = 10;
    /** 按用户名或昵称模糊搜索 */
    @Size(max = 50)
    private String keyword;
    @Pattern(regexp = "USER|CANTEEN|ADMIN")
    private String role;
    @Pattern(regexp = "ENABLED|DISABLED")
    private String status;
}
