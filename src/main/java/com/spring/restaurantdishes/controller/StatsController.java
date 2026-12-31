package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.AdminStatsOverviewVO;
import com.spring.restaurantdishes.model.VO.CanteenOverviewVO;
import com.spring.restaurantdishes.model.VO.CanteenTicketStatsVO;
import com.spring.restaurantdishes.model.VO.DishTrendVO;
import com.spring.restaurantdishes.service.StatsService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 统计分析接口（第 13 章）
 */
@RestController
@RequestMapping("/api")
public class StatsController {
    @Autowired
    private StatsService statsService;

    //13.1 菜品评分趋势（公开）
    @GetMapping("/stats/dishes/{id}/trend")
    public Result<DishTrendVO> dishTrend(@PathVariable("id") Long id,
                                         @RequestParam(defaultValue = "30") Integer days) {
        return statsService.getDishTrend(id, days);
    }

    //13.2 食堂公开概览（公开）
    @GetMapping("/stats/canteens/{id}/overview")
    public Result<CanteenOverviewVO> canteenOverview(@PathVariable("id") Long id) {
        return statsService.getCanteenOverview(id);
    }

    //13.3 食堂端工单统计（CANTEEN）
    @GetMapping("/canteen/stats/tickets")
    public Result<CanteenTicketStatsVO> canteenTicketStats(@RequestParam(required = false) String startDate,
                                                           @RequestParam(required = false) String endDate) {
        Map<String, Object> claims = threadLocalUtils.get();
        if (claims == null || !"CANTEEN".equals(claims.get("role"))) {
            throw new BizException("仅食堂工作人员可访问", 403);
        }
        Long staffId = (Long) claims.get("userId");
        return statsService.getCanteenTicketStats(staffId, startDate, endDate);
    }

    //13.4 管理员全局统计（ADMIN）
    @GetMapping("/admin/stats/overview")
    public Result<AdminStatsOverviewVO> adminOverview(@RequestParam(required = false) Long canteenId,
                                                      @RequestParam(required = false) String startDate,
                                                      @RequestParam(required = false) String endDate) {
        Map<String, Object> claims = threadLocalUtils.get();
        if (claims == null || !"ADMIN".equals(claims.get("role"))) {
            throw new BizException("无管理员权限", 403);
        }
        return statsService.getAdminOverview(canteenId, startDate, endDate);
    }
}
