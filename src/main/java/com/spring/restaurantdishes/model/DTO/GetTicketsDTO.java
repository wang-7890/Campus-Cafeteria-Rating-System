package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class GetTicketsDTO {
    @Min(value = 1, message = "页码必须大于等于1")
    private Integer page = 1;

    @Min(value = 1, message = "每页数量必须大于等于1")
    @Max(value = 50, message = "每页最多查询50条")
    private Integer size = 10;

    /** 工单状态：不传查全部状态 */
    @Pattern(regexp = "PENDING|ACCEPTED|PROCESSING|PENDING_REVIEW|COMPLETED|CLOSED", message = "工单状态不合法")
    private String status;

    /** 问题分类：不传查全部分类 */
    @Pattern(regexp = "TASTE|PORTION|PRICE|QUEUE|SERVICE|OTHER", message = "问题分类不合法")
    private String category;

    /** 关键词模糊搜索 */
    @Size(max = 50, message = "关键词最多50字")
    private String keyword;

    /** 创建日期起止（yyyy-MM-dd） */
    @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}", message = "日期格式应为yyyy-MM-dd")
    private String startDate;

    @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}", message = "日期格式应为yyyy-MM-dd")
    private String endDate;

}
