package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 审核评价请求体（接口文档 8.5）
 * HIDE 时 reason 必填（2～200 字，Service 校验下限）；reportIds 必须属于该评价。
 */
@Data
public class AuditReviewRequest {
    @NotBlank(message = "审核动作不能为空")
    @Pattern(regexp = "HIDE|RESTORE", message = "审核动作只支持HIDE、RESTORE")
    private String action;

    @Size(max = 200, message = "审核原因最多200字")
    private String reason;

    private List<Long> reportIds;
}
