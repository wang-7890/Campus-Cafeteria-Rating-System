package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class WarningStatusDTO {
    @NotBlank
    @Pattern(regexp = "OPEN|ACKNOWLEDGED|PROCESSING|RESOLVED", message = "预警状态不合法")
    private String status;
}
