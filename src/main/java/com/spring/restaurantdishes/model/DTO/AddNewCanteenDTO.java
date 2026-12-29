package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AddNewCanteenDTO {
    @NotBlank(message = "名称不能为空")
    @Size(min = 1,max = 30)
    private String name;
    /** 位置说明，接口文档 9.3 可选 */
    @Size(max = 100)
    private String location;
}
