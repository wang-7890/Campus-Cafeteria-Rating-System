package com.spring.restaurantdishes.model.DataBase;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.spring.restaurantdishes.model.enums.userStatus;
import lombok.Data;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * User 表实体。
 */
@Data
@Table("user")
public class User {
    @Id(keyType = KeyType.Auto)
    private Long id;
    private String username;
    private String nickname;
    /** USER-学生 / CANTEEN-食堂工作人员 / ADMIN-管理员 */
    private String role;

    @JsonIgnore
    @ToString.Exclude
    private String password;

    /** ENABLED-启用 / DISABLED-禁用（禁用后不能登录，已有会话失效） */
    private userStatus status;

    /** 最近一次登录时间 */
    private LocalDateTime lastLoginAt;
    @Column(onInsertValue = "now()")
    private LocalDateTime createdAt;
}
