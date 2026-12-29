package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改食堂请求体（接口文档 9.4）：name、location、status 均必填
 */
@Data
public class UpdateCanteenDTO {
    @NotBlank(message = "名称不能为空")
    @Size(min = 1, max = 30, message = "名称需为1～30个字符")
    private String name;

    @NotBlank(message = "位置不能为空")
    @Size(max = 100, message = "位置最多100字")
    private String location;

    @NotBlank(message = "状态不能为空")
    @Pattern(regexp = "ENABLED|DISABLED", message = "状态只支持ENABLED、DISABLED")
    private String status;
}
