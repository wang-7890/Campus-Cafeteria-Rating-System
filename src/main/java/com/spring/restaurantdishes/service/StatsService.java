package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.AdminStatsOverviewVO;
import com.spring.restaurantdishes.model.VO.CanteenOverviewVO;
import com.spring.restaurantdishes.model.VO.CanteenTicketStatsVO;
import com.spring.restaurantdishes.model.VO.DishTrendVO;

public interface StatsService {
    Result<DishTrendVO> getDishTrend(Long dishId, Integer days);

    Result<CanteenOverviewVO> getCanteenOverview(Long canteenId);

    Result<CanteenTicketStatsVO> getCanteenTicketStats(Long staffId, String startDate, String endDate);

    Result<AdminStatsOverviewVO> getAdminOverview(Long canteenId, String startDate, String endDate);
}
