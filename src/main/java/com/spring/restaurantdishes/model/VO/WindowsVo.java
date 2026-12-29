package com.spring.restaurantdishes.model.VO;

import com.spring.restaurantdishes.model.enums.CanteenStatus;
import lombok.Data;

@Data
public class WindowsVo {
    private Long windowId;
    private String name;
    private Long canteenId;
    private CanteenStatus status;
}
