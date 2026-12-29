package com.spring.restaurantdishes.model.VO;

import com.spring.restaurantdishes.model.enums.CanteenStatus;
import lombok.Data;

@Data
public class CanteensVo {
    private Long canteenId;
    private String name;
    private String location;
    private CanteenStatus status;
}
