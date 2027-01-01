package com.spring.restaurantdishes.model.VO;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理员用户分页项（接口文档 14.1）：不含密码
 */
@Data
public class AdminUserVO {
    private Long id;
    private String username;
    private String nickname;
    private String role;
    private String status;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastLoginAt;
}
