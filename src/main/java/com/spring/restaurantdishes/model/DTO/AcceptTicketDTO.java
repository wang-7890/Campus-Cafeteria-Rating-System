package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 受理工单请求体（接口文档 11.5）：JSON body，reply 2~500 字、version 必填
 */
@Data
public class AcceptTicketDTO {
    @NotBlank(message = "受理说明不能为空")
    @Size(min = 2, max = 500, message = "受理说明需为2～500字")
    private String reply;

    @NotNull(message = "版本号不能为空")
    private Long version;
}
