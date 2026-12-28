package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 修改评价请求体（接口文档 5.2）：
 * 字段与发表评价一致，rating、content 必填，其余可选。
 */
@Data
public class UpdateReviewRequest {
    @NotNull(message = "评分不能为空")
    @Min(value = 1, message = "评分必须为1～5的整数")
    @Max(value = 5, message = "评分必须为1～5的整数")
    private Integer rating;

    @NotBlank(message = "评价内容不能为空")
    @Size(max = 500, message = "评价内容最多500个字符")
    private String content;

    @Min(value = 1, message = "口味评分必须为1～5的整数")
    @Max(value = 5, message = "口味评分必须为1～5的整数")
    private Integer tasteRating;

    @Min(value = 1, message = "分量评分必须为1～5的整数")
    @Max(value = 5, message = "分量评分必须为1～5的整数")
    private Integer portionRating;

    @Min(value = 1, message = "性价比评分必须为1～5的整数")
    @Max(value = 5, message = "性价比评分必须为1～5的整数")
    private Integer valueRating;

    /** 最多 5 个、去重、每个 1～15 字，由 Service 校验；提交即全量替换原标签 */
    @Size(max = 5, message = "标签最多5个")
    private List<String> tags;
}
