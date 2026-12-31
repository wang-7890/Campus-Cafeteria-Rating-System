package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.model.DTO.GetNotificationDTO;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.MyNotificationVO;

import java.util.Map;

public interface NotificationService {
    Result<PageBean<MyNotificationVO>> getNotifications(GetNotificationDTO request, Long userId);

    Result<Map<String,Integer>> countUnread(Long userId);

    Result<Map<String, Integer>> readAll(Long userId);

    Result<Void> readOne(Long userId, Long notificationId);
}
