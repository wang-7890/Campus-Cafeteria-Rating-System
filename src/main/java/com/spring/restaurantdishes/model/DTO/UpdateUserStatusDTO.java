package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 启用或禁用用户请求体（接口文档 14.3）：reason 禁用时必填（2~200 字，Service 校验）
 */
@Data
public class UpdateUserStatusDTO {
    @NotBlank
    @Pattern(regexp = "ENABLED|DISABLED", message = "状态只支持ENABLED、DISABLED")
    private String status;

    @Size(max = 200)
    private String reason;
}
