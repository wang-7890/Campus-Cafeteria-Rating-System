package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateTicketDTO {
    @NotNull
    private Long dishId;
    private Long reviewId;
    @NotNull(message = "工单分类不能为空")
    @Pattern(regexp = "TASTE|PORTION|PRICE|QUEUE|SERVICE|OTHER")
    private String category;
    @NotBlank
    @Size(min = 2,max = 50,message = "工单标题字数为2-50字")
    private String title;
    @NotBlank
    @Size(min = 5,max = 500,message = "工单描述字数为2-50字")
    private String description;
    @Size(min = 8,max = 64,message = "8～64 位客户端请求 ID")
    private String clientRequestId;
}
