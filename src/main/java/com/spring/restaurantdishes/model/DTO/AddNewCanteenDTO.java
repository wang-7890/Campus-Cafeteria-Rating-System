package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AddNewCanteenDTO {
    @NotBlank(message = "名称不能为空")
    @Size(min = 1,max = 30)
    private String name;
    @NotBlank(message = "位置不能为空")
    @Size(max = 100)
    private String location;
}
