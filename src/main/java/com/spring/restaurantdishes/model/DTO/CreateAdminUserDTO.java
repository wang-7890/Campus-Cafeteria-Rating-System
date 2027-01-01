package com.spring.restaurantdishes.model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员创建后台账号请求体（接口文档 14.2）
 */
@Data
public class CreateAdminUserDTO {
    @NotBlank
    @Pattern(regexp = "^[a-zA-Z0-9_]{4,20}$", message = "用户名必须为4～20位字母、数字或下划线")
    private String username;

    @NotBlank
    @Size(min = 6, max = 20, message = "初始密码长度必须为6～20个字符")
    private String password;

    @NotBlank
    @Size(min = 1, max = 20, message = "昵称需为1～20个字符")
    private String nickname;

    @NotBlank
    @Pattern(regexp = "USER|CANTEEN|ADMIN", message = "角色只支持USER、CANTEEN、ADMIN")
    private String role;

    public void setUsername(String username) {
        this.username = username == null ? null : username.strip();
    }

    public void setNickname(String nickname) {
        this.nickname = nickname == null ? null : nickname.strip();
    }
}
