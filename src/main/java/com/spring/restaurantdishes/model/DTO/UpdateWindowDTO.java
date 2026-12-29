package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 修改窗口请求体（接口文档 9.6）：
 * 四字段均必填，staffUserIds 可为空数组；全量更新窗口授权。
 */
@Data
public class UpdateWindowDTO {
    @NotNull(message = "食堂ID不能为空")
    private Long canteenId;

    @NotBlank(message = "窗口名称不能为空")
    @Size(max = 50, message = "窗口名称最多50字")
    private String name;

    @NotBlank(message = "状态不能为空")
    @Pattern(regexp = "ENABLED|DISABLED", message = "状态只支持ENABLED、DISABLED")
    private String status;

    @NotNull(message = "授权人员列表不能为空，清空请传空数组")
    private List<Long> staffUserIds;
}
