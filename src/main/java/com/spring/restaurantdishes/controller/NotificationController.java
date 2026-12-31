package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.model.DTO.GetNotificationDTO;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.MyNotificationVO;
import com.spring.restaurantdishes.service.NotificationService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class NotificationController {
    @Autowired
    private NotificationService notificationService;

    @GetMapping("/notifications")
    public Result<PageBean<MyNotificationVO>> getMyNotifications(@Validated @ModelAttribute GetNotificationDTO request) {
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        return notificationService.getNotifications(request, userId);
    }

    @GetMapping("/notifications/unread-count")
    public Result<Map<String,Integer>> countUnread(){
        Map<String,Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        return notificationService.countUnread(userId);
    }
    @PutMapping("/notifications/read-all")
    public Result<Map<String,Integer>> read(){
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        return notificationService.readAll(userId);
    }

    @PutMapping("/notifications/{id}/read")
    public Result<Void> readOne(@PathVariable("id")Long notificationId){
        Map<String,Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        return notificationService.readOne(userId,notificationId);
    }
}
