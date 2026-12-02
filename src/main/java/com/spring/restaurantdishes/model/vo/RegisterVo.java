package com.spring.restaurantdishes.model.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 接口返回的公开用户信息。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class RegisterVo {
    private String token;
    private String tokenType = "Bearer";
    private Integer expiresIn = 7200;
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    @Builder
    public static class userInfo{
        private Number id;
        private String username;
        private String nickname;
        private String role;
    }

}
