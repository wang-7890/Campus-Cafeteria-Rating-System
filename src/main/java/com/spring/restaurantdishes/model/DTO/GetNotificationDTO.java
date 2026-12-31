package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class GetNotificationDTO {
    @Min(1)
    private Integer page = 1;
    @Min(1)
    @Max(50)
    private Integer size = 10;

    @Pattern(regexp = "UNREAD|READ")
    private String readStatus;

    @Pattern(regexp = "REVIEW_REPLY|REVIEW_AUDIT|TICKET_STATUS|SYSTEM")
    private String type;
}
