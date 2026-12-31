package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 进展说明/整改说明 + 版本号请求体（接口文档 11.6 更新进展、11.7 提交整改结果共用）
 */
@Data
public class TicketReplyDTO {
    @NotBlank(message = "说明不能为空")
    @Size(min = 2, max = 500, message = "说明需为2～500字")
    private String reply;

    @NotNull(message = "版本号不能为空")
    private Long version;
}
