package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReportReviewRequest {
    @NotBlank(message = "举报类型不能为空")
    @Pattern(regexp = "ABUSE|AD|FALSE_INFO|PRIVACY|OTHER")
    private String reasonType;
    @Size(max = 300,message = "补充说明最多300字")
    private String description;
}
