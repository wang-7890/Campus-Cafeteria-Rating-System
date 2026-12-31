package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员强制关闭工单请求体（接口文档 11.9）
 */
@Data
public class CloseTicketDTO {
    @NotBlank(message = "关闭原因不能为空")
    @Size(min = 2, max = 200, message = "关闭原因需为2～200字")
    private String reason;

    @NotNull(message = "版本号不能为空")
    private Long version;
}
