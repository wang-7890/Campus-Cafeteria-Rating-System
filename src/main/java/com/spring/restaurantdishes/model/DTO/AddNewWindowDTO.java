package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class AddNewWindowDTO {
    @NotNull(message = "食堂ID不能为空")
    private Long canteenId;
    @NotBlank(message = "窗口名称不能为空")
    @Size(max = 50, message = "窗口名称最多50字")
    private String name;
    private List<Long> staffUserIds;
}
