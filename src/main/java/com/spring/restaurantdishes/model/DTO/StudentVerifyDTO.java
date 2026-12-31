package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StudentVerifyDTO {
    @NotBlank
    @Pattern(regexp = "PASS|RETURN")
    private String result;
    @Size(min = 2,max = 300)
    private String comment;
    @NotNull(message = "版本号不能为空")
    private Long version;
}
