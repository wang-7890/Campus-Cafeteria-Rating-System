package com.spring.restaurantdishes.model.VO;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReviewReplyItem {
    //回复 id
    private Long id;
    //评价 id
    private Long reviewId;
    //回复内容
    @Size(min = 2,max = 500,message = "回复内容为2-500字")
    private String content;
    //回复人显示名称
    private String replierNickName;
    //role
    @Pattern(regexp = "CANTEEN|ADMIN")
    private String role;
    //回复时间
    private String createdAt;

}
