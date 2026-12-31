package com.spring.restaurantdishes.service.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.spring.restaurantdishes.Mapper.DishMapper;
import com.spring.restaurantdishes.Mapper.ReviewMapper;
import com.spring.restaurantdishes.Mapper.StatsMapper;
import com.spring.restaurantdishes.Mapper.WindowStaffMapper;
import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DataBase.Canteen;
import com.spring.restaurantdishes.model.DataBase.Dish;
import com.spring.restaurantdishes.model.DataBase.WindowStaff;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.*;
import com.spring.restaurantdishes.service.StatsService;
import com.spring.restaurantdishes.Mapper.CanteenMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class StatsServiceImpl implements StatsService {
    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private ReviewMapper reviewMapper;
    @Autowired
    private CanteenMapper canteenMapper;
    @Autowired
    private WindowStaffMapper windowStaffMapper;
    @Autowired
    private StatsMapper statsMapper;

    /**
     * 13.1 菜品评分趋势：只统计 VISIBLE 有效评价。
     * 统一采用"后端补齐连续日期"规则：返回恰好 days 天的日期序列，无评价的日期各项为 0。
     */
    @Override
    public Result<DishTrendVO> getDishTrend(Long dishId, Integer days) {
        if (days == null || !Set.of(7, 30, 90).contains(days)) {
            throw new BizException("days 仅支持 7、30、90", 400);
        }
        Dish dish = dishMapper.selectOneById(dishId);
        if (dish == null || !Integer.valueOf(1).equals(dish.getStatus())) {
            throw new BizException("菜品不存在或已下架", 404);
        }

        LocalDate startDate = LocalDate.now().minusDays(days - 1L);
        List<DishTrendDayVO> rows = reviewMapper.selectDailyTrend(dishId, startDate.atStartOfDay());

        Map<String, DishTrendDayVO> byDate = new HashMap<>();
        for (DishTrendDayVO row : rows) {
            byDate.put(row.getDate(), row);
        }

        List<DishTrendDayVO> items = new ArrayList<>(days);
        for (int i = 0; i < days; i++) {
            LocalDate day = startDate.plusDays(i);
            String key = day.format(DateTimeFormatter.ISO_LOCAL_DATE);
            DishTrendDayVO item = byDate.get(key);
            items.add(item == null ? zeroDay(key) : item);
        }

        DishTrendVO vo = new DishTrendVO();
        vo.setDishId(dishId);
        vo.setItems(items);
        return Result.success(vo);
    }

    /**
     * 13.2 食堂公开概览：只返回聚合数据，不泄露学生明细；只统计 VISIBLE 有效评价。
     */
    @Override
    public Result<CanteenOverviewVO> getCanteenOverview(Long canteenId) {
        Canteen canteen = canteenMapper.selectOneById(canteenId);
        if (canteen == null) {
            throw new BizException("食堂不存在", 404);
        }
        CanteenOverviewVO vo = statsMapper.selectCanteenReviewSummary(canteenId);
        vo.setCanteenId(canteen.getId());
        vo.setCanteenName(canteen.getName());
        vo.setDishCount(statsMapper.countOnSaleDishesByCanteen(canteenId));
        vo.setCompletedTicketCount(statsMapper.countCompletedTicketsByCanteen(canteenId));
        vo.setCommonTags(statsMapper.selectCanteenCommonTags(canteenId));
        if (vo.getReviewCount() == null) {
            vo.setReviewCount(0L);
        }
        if (vo.getAvgRating() == null) {
            vo.setAvgRating(BigDecimal.ZERO);
        }
        return Result.success(vo);
    }

    /**
     * 13.3 食堂端工单统计：只统计授权窗口；日期跨度最大 90 天（不传默认最近 30 天）。
     */
    @Override
    public Result<CanteenTicketStatsVO> getCanteenTicketStats(Long staffId, String startDate, String endDate) {
        LocalDate end = hasText(endDate) ? parseDate(endDate) : LocalDate.now();
        LocalDate start = hasText(startDate) ? parseDate(startDate) : end.minusDays(29);
        if (start.isAfter(end)) {
            throw new BizException("startDate 不能晚于 endDate", 400);
        }
        if (ChronoUnit.DAYS.between(start, end) > 90) {
            throw new BizException("起止日期跨度不能超过 90 天", 400);
        }
        LocalDateTime startTime = start.atStartOfDay();
        LocalDateTime endTime = end.plusDays(1).atStartOfDay();

        CanteenTicketStatsVO vo = new CanteenTicketStatsVO();
        List<Long> windowIds = windowStaffMapper.selectListByQuery(
                        QueryWrapper.create().where(WindowStaff::getUserId).eq(staffId))
                .stream().map(WindowStaff::getWindowId).distinct().toList();
        if (windowIds.isEmpty()) {
            vo.setStatusCounts(Map.of());
            vo.setCategoryCounts(Map.of());
            vo.setCompletedCount(0L);
            vo.setAvgAcceptMinutes(BigDecimal.ZERO);
            vo.setAvgCompleteMinutes(BigDecimal.ZERO);
            vo.setReturnCount(0L);
            vo.setWindowStats(List.of());
            return Result.success(vo);
        }

        List<NameCountVO> statusCounts = statsMapper.selectTicketStatusCounts(windowIds, startTime, endTime);
        vo.setStatusCounts(toMap(statusCounts));
        vo.setCategoryCounts(toMap(statsMapper.selectTicketCategoryCounts(windowIds, startTime, endTime)));

        long completedCount = statusCounts.stream()
                .filter(s -> "COMPLETED".equals(s.getName()))
                .mapToLong(NameCountVO::getCount).sum();
        vo.setCompletedCount(completedCount);
        vo.setAvgAcceptMinutes(nvl(statsMapper.selectAvgAcceptMinutes(windowIds, startTime, endTime)));
        vo.setAvgCompleteMinutes(nvl(statsMapper.selectAvgCompleteMinutes(windowIds, startTime, endTime)));
        vo.setReturnCount(statsMapper.countReturnLogsByWindow(windowIds, startTime, endTime));

        List<WindowTicketStatVO> windowStats = statsMapper.selectWindowTicketStats(windowIds, startTime, endTime);
        for (WindowTicketStatVO w : windowStats) {
            long total = nvl(w.getTicketCount());
            long done = nvl(w.getCompletedCount());
            w.setCompletionRate(ratio(done, total));
        }
        vo.setWindowStats(windowStats);
        return Result.success(vo);
    }

    /**
     * 13.4 管理员全局统计：时间筛选作用于"创建时间"指标；状态类指标（隐藏评价、待处理举报、启禁用用户）取当前值。
     */
    @Override
    public Result<AdminStatsOverviewVO> getAdminOverview(Long canteenId, String startDate, String endDate) {
        LocalDateTime startTime = hasText(startDate) ? parseDate(startDate).atStartOfDay() : null;
        LocalDateTime endTime = hasText(endDate) ? parseDate(endDate).plusDays(1).atStartOfDay() : null;
        if (startTime != null && endTime != null && !startTime.isBefore(endTime)) {
            throw new BizException("startDate 不能晚于 endDate", 400);
        }

        AdminStatsOverviewVO vo = new AdminStatsOverviewVO();
        vo.setEnabledUserCount(statsMapper.countUsersByStatus("ENABLED"));
        vo.setDisabledUserCount(statsMapper.countUsersByStatus("DISABLED"));
        vo.setOnSaleDishCount(statsMapper.countDishesByStatus(1));
        vo.setOffSaleDishCount(statsMapper.countDishesByStatus(0));
        vo.setSoldOutDishCount(statsMapper.countTodaySoldOutDishes());
        vo.setNewReviewCount(statsMapper.countVisibleReviews(canteenId, startTime, endTime));
        vo.setHiddenReviewCount(statsMapper.countHiddenReviews());
        vo.setPendingReportCount(statsMapper.countPendingReports());
        vo.setTicketStatusCounts(toMap(statsMapper.selectGlobalTicketStatusCounts(canteenId, startTime, endTime)));
        vo.setAvgCompleteMinutes(nvl(statsMapper.selectGlobalAvgCompleteMinutes(canteenId, startTime, endTime)));

        long results = statsMapper.countReviewResults(canteenId, startTime, endTime);
        long returns = statsMapper.countReviewReturns(canteenId, startTime, endTime);
        vo.setReviewReturnRate(ratio(returns, results));

        List<CanteenStatItemVO> items = statsMapper.selectCanteenStatItems(canteenId, startTime, endTime);
        for (CanteenStatItemVO item : items) {
            item.setCompletionRate(ratio(nvl(item.getCompletedCount()), nvl(item.getTicketCount())));
        }
        vo.setCanteenStats(items);
        return Result.success(vo);
    }

    private LocalDate parseDate(String text) {
        try {
            return LocalDate.parse(text.strip(), DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException e) {
            throw new BizException("日期格式必须为yyyy-MM-dd", 400);
        }
    }

    private Map<String, Long> toMap(List<NameCountVO> list) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (NameCountVO item : list) {
            map.put(item.getName(), item.getCount());
        }
        return map;
    }

    private BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private long nvl(Long value) {
        return value == null ? 0L : value;
    }

    private BigDecimal ratio(long part, long total) {
        if (total == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(part).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }

    private boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private DishTrendDayVO zeroDay(String date) {
        DishTrendDayVO day = new DishTrendDayVO();
        day.setDate(date);
        day.setAvgRating(BigDecimal.ZERO);
        day.setReviewCount(0L);
        day.setTasteAvg(BigDecimal.ZERO);
        day.setPortionAvg(BigDecimal.ZERO);
        day.setValueAvg(BigDecimal.ZERO);
        return day;
    }
}
