package com.spring.restaurantdishes.model.VO;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class TicketItem {
    private Long id;
    private String ticketNo;
    private Long dishId;
    private Long reviewId;
    private String category;
    private String title;
    private String description;
    private String status;
    private Long creatorId;
    private Long windowId;
    private Long assigneeId;
    private String reply;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishedAt;
    private Integer version;

    // 11.4 详情附带字段（联查填充；纯列表查询不查这几列时保持 null）
    private String dishName;
    private String windowName;
    private String creatorNickname;
    private String assigneeNickname;
}
