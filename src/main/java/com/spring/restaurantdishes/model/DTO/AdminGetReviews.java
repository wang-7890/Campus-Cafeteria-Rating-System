package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员分页查询评价（接口文档 8.4）
 */
@Data
public class AdminGetReviews {
    @Min(1)
    private Integer page = 1;
    @Min(1)
    @Max(50)
    private Integer size = 10;
    /** 按评价内容或菜品名称搜索 */
    @Size(max = 50, message = "搜索关键词最多50个字符")
    private String keyword;
    @Pattern(regexp = "VISIBLE|HIDDEN", message = "状态只支持VISIBLE、HIDDEN")
    private String status;
    /** 筛选具有相应举报状态的评价 */
    @Pattern(regexp = "PENDING|RESOLVED|REJECTED", message = "举报状态不合法")
    private String reportStatus;
    private Long canteenId;
    private Long windowId;
    /** 评价创建日期筛选，格式 yyyy-MM-dd */
    @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}", message = "日期格式应为yyyy-MM-dd")
    private String startDate;
    @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}", message = "日期格式应为yyyy-MM-dd")
    private String endDate;
}
