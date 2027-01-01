package com.spring.restaurantdishes.model.VO;

import lombok.Data;

/**
 * 通用"名称-数量"聚合行（用于状态/分类计数在 Service 中转 Map）
 */
@Data
public class NameCountVO {
    private String name;
    private Long count;
}
