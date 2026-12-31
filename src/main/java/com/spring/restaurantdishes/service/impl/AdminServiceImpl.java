package com.spring.restaurantdishes.service.impl;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.spring.restaurantdishes.Mapper.CanteenMapper;
import com.spring.restaurantdishes.Mapper.CanteenWindowMapper;
import com.spring.restaurantdishes.Mapper.DishMapper;
import com.spring.restaurantdishes.Mapper.DishSupplyMapper;
import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DataBase.Canteen;
import com.spring.restaurantdishes.model.DataBase.CanteenWindow;
import com.spring.restaurantdishes.model.DataBase.DishSupply;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.DTO.AdminAddDish;
import com.spring.restaurantdishes.model.DTO.AdminGetDishes;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.DataBase.Dish;
import com.spring.restaurantdishes.model.enums.dishSupplyStatus;
import com.spring.restaurantdishes.service.AdminService;
import com.spring.restaurantdishes.service.DishService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
public class AdminServiceImpl implements AdminService {
    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private DishService dishService;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private DishSupplyMapper dishSupplyMapper;
    @Autowired
    private CanteenMapper canteenMapper;
    @Autowired
    private CanteenWindowMapper canteenWindowMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private com.spring.restaurantdishes.service.KnowledgeAsyncService knowledgeAsyncService;

    @Override
    public Result<PageBean<Dish>> getDishesDetail(AdminGetDishes adminGetDishes) {
        int pageNum = adminGetDishes.getPage();
        int pageSize = adminGetDishes.getSize();

        QueryWrapper wrapper = QueryWrapper.create();
        // status 为 null（不传）表示全部；直接 switch 会对 null 拆箱抛 NPE
        Integer status = adminGetDishes.getStatus();
        if (status != null) {
            switch (status) {
                case 1:
                    wrapper.and(Dish::getStatus).eq(1);
                    break;
                case 0:
                    wrapper.and(Dish::getStatus).eq(0);
                    break;
                default:
                    break;
            }
        }
        if (StringUtils.hasText(adminGetDishes.getKeyword())) {
            wrapper.and(Dish::getName).like(adminGetDishes.getKeyword());
        }
        if (StringUtils.hasText(adminGetDishes.getCanteenName())) {
            wrapper.and(Dish::getCanteenName).eq(adminGetDishes.getCanteenName());
        }
        if (StringUtils.hasText(adminGetDishes.getCategory())) {
            wrapper.and(Dish::getCategory).eq(adminGetDishes.getCategory());
        }
        if (adminGetDishes.getWindowId() != null) {
            wrapper.and(Dish::getWindowId).eq(adminGetDishes.getWindowId());
        }
        if (StringUtils.hasText(adminGetDishes.getSupplyStatus())) {
            List<Long> dishIds = dishSupplyMapper.selectSoldOutDishIds(currentMealPeriod());
            if ("SOLD_OUT".equals(adminGetDishes.getSupplyStatus())) {
                if (dishIds.isEmpty()) {
                    return Result.success(emptyDishPage(pageNum, pageSize));
                }
                wrapper.and(Dish::getId).in(dishIds);
            } else if (!dishIds.isEmpty()) {
                wrapper.and(Dish::getId).notIn(dishIds);
            }
        }
        // 接口文档 6.1：创建时间倒序、菜品 ID 倒序
        wrapper.orderBy(Dish::getCreatedAt, false).orderBy(Dish::getId, false);
        Page<Dish> dishes = dishMapper.paginate(pageNum, pageSize, wrapper);

        PageBean<Dish> dishPageBean = new PageBean<>();
        dishPageBean.setList(dishes.getRecords());
        dishPageBean.setPage(dishes.getPageNumber());
        dishPageBean.setPages(dishes.getTotalPage());
        dishPageBean.setTotal(dishes.getTotalRow());
        dishPageBean.setSize(dishes.getPageSize());
        return Result.success(dishPageBean);
    }

    private String currentMealPeriod() {
        int hour = LocalTime.now().getHour();
        if (hour < 10) return "BREAKFAST";   // 10 点前 → 早餐
        if (hour < 15) return "LUNCH";       // 15 点前 → 午餐
        return "DINNER";                      // 其余     → 晚餐
    }

    private PageBean<Dish> emptyDishPage(int pageNum, int pageSize) {
        PageBean<Dish> empty = new PageBean<>();
        empty.setList(List.of());
        empty.setPage(pageNum);
        empty.setSize(pageSize);
        empty.setTotal(0L);
        empty.setPages(0);
        return empty;
    }

    /**
     * 校验食堂/窗口绑定（接口文档 6.2/6.3）：
     * canteenId 传入时必须存在且名称与 canteenName 对应；windowId 传入时必须存在且属于目标食堂。
     */
    private void validateBinding(AdminAddDish request) {
        Long targetCanteenId = request.getCanteenId();
        if (targetCanteenId != null) {
            Canteen canteen = canteenMapper.selectOneById(targetCanteenId);
            if (canteen == null) {
                throw new BizException("食堂不存在", 400);
            }
            if (!canteen.getName().equals(request.getCanteenName())) {
                throw new BizException("食堂ID与食堂名称不匹配", 400);
            }
        }
        if (request.getWindowId() != null) {
            CanteenWindow window = canteenWindowMapper.selectOneById(request.getWindowId());
            if (window == null) {
                throw new BizException("窗口不存在", 400);
            }
            if (targetCanteenId == null) {
                Canteen canteen = canteenMapper.selectOneByQuery(
                        QueryWrapper.create().where(Canteen::getName).eq(request.getCanteenName()));
                targetCanteenId = canteen == null ? null : canteen.getId();
            }
            if (targetCanteenId == null || !targetCanteenId.equals(window.getCanteenId())) {
                throw new BizException("窗口不属于目标食堂", 400);
            }
        }
    }

    /**
     * 维护当日 ALL_DAY 供应记录（接口文档 6.2/6.3 的 supplyStatus）：
     * 传入时先删当日 ALL_DAY 记录再插入（uk_dish_date_meal 唯一约束）；不传则不改动，无记录视为 AVAILABLE。
     */
    private void upsertTodaySupply(Long dishId, String supplyStatus) {
        if (!StringUtils.hasText(supplyStatus)) {
            return;
        }
        dishSupplyMapper.deleteByQuery(QueryWrapper.create()
                .where(DishSupply::getDishId).eq(dishId)
                .and(DishSupply::getSupplyDate).eq(LocalDate.now())
                .and(DishSupply::getMealPeriod).eq("ALL_DAY"));
        DishSupply supply = new DishSupply();
        supply.setDishId(dishId);
        supply.setSupplyDate(LocalDate.now());
        supply.setMealPeriod("ALL_DAY");
        supply.setSupplyStatus(dishSupplyStatus.valueOf(supplyStatus));
        supply.setVersion(0);
        dishSupplyMapper.insert(supply);
    }

    @Override
    public Result<Map<String, Long>> addNew(AdminAddDish newDish) {
        validateBinding(newDish);
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        Dish dish = new Dish();
        Result<Map<String, Long>> result = transactionTemplate.execute(status -> {
            dish.setAvgRating(BigDecimal.valueOf(0));
            dish.setStatus(newDish.getStatus());
            dish.setCategory(newDish.getCategory());
            dish.setReviewCount(0L);
            dish.setImageUrl(newDish.getImgUrl());
            dish.setCanteenName(newDish.getCanteenName());
            dish.setName(newDish.getName());
            dish.setPrice(newDish.getPrice());
            dish.setDescription(newDish.getDescription());
            dish.setWindowName(newDish.getWindowName());
            dish.setCanteenId(newDish.getCanteenId());
            dish.setWindowId(newDish.getWindowId());

            dishMapper.insert(dish);
            upsertTodaySupply(dish.getId(), newDish.getSupplyStatus());
            return Result.success(Map.of("dishId", dish.getId()));
        });
        if (dish.getStatus() == 1) {
            dishService.syncNewDishHotList(dish);
        }
        knowledgeAsyncService.syncDishAfterCommit(dish.getId());
        return result;
    }

    @Override
    public Result<Void> updateDish(Long id, AdminAddDish newDish) {
        if (dishMapper.selectOneById(id) == null) {
            throw new BizException("菜品不存在", 404);
        }
        validateBinding(newDish);
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        Result<Void> result = transactionTemplate.execute(status -> {
            Dish dish = new Dish();
            dish.setId(id);
            dish.setName(newDish.getName());
            dish.setCanteenName(newDish.getCanteenName());
            dish.setWindowName(newDish.getWindowName());
            dish.setCategory(newDish.getCategory());
            dish.setPrice(newDish.getPrice());
            dish.setDescription(newDish.getDescription());
            dish.setImageUrl(newDish.getImgUrl());
            dish.setStatus(newDish.getStatus());
            dish.setCanteenId(newDish.getCanteenId());
            dish.setWindowId(newDish.getWindowId());
            dishMapper.update(dish);
            upsertTodaySupply(id, newDish.getSupplyStatus());
            return Result.successMessage("修改成功");
        });

        try {
            stringRedisTemplate.delete("canteen:dish:detail:" + id);
        } catch (Exception exception) {
            log.warn("菜品详情缓存删除失败, dishId={}, 由缓存TTL兜底", id, exception);
        }
        syncHotDishList(dishMapper.selectOneById(id));
        knowledgeAsyncService.syncDishAfterCommit(id);
        return result;
    }

    @Override
    public Result<Void> deleteDish(Long id) {
        Dish dish = dishMapper.selectOneById(id);
        if (dish == null) {
            throw new BizException("菜品不存在", 404);
        }
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        Result<Void> result = transactionTemplate.execute(status -> {
            Dish update = new Dish();
            update.setStatus(0);
            QueryWrapper wrapper = QueryWrapper.create().where(Dish::getId).eq(id).and(Dish::getStatus).eq(1);
            int rows = dishMapper.updateByQuery(update, wrapper);
            if (rows == 0) {
                throw new BizException("菜品已处于下架状态", 409);
            }
            return Result.successMessage("下架成功");
        });
        // 错误分支在事务内已抛异常回滚，能走到这里必然提交成功
        try {
            stringRedisTemplate.delete("canteen:dish:detail:" + id);
        } catch (Exception e) {
            log.warn("菜品详情缓存删除失败, dishId={}, 由缓存TTL兜底", id, e);
        }
        dish.setStatus(0);
        syncHotDishList(dish);
        knowledgeAsyncService.syncDishAfterCommit(id);
        return result;
    }

    private void syncHotDishList(Dish dish) {
        try {
            if (dish.getStatus() == 1) {
                if (stringRedisTemplate.hasKey("canteen:hot:dishes")) {
                    stringRedisTemplate.opsForZSet().add("canteen:hot:dishes", String.valueOf(dish.getId()), hotScore(dish));
                } else {
                    rebuildHotDishList();
                }
            } else {
                stringRedisTemplate.opsForZSet().remove("canteen:hot:dishes", String.valueOf(dish.getId()));
            }
        } catch (Exception e) {
            log.warn("热门榜同步失败, dishId={}, 依赖后续全量校准恢复", dish.getId(), e);
        }
    }

    private void rebuildHotDishList() {
        try {
            QueryWrapper queryWrapper = QueryWrapper.create().where(Dish::getStatus).eq(1);
            List<Dish> dishList = dishMapper.selectListByQueryAs(queryWrapper, Dish.class);
            Set<ZSetOperations.TypedTuple<String>> tuples = new HashSet<>();
            for (Dish dish : dishList) {
                tuples.add(ZSetOperations.TypedTuple.of(String.valueOf(dish.getId()), hotScore(dish)));
            }
            stringRedisTemplate.opsForZSet().add("canteen:hot:dishes", tuples);
        } catch (Exception exception) {
            log.warn("热门榜懒重建失败, 本次直接返回PostgreSQL查询结果", exception);
        }
    }

    private double hotScore(Dish dish) {
        BigDecimal avgRating = dish.getAvgRating() == null ? BigDecimal.ZERO : dish.getAvgRating();
        long reviewCount = dish.getReviewCount() == null ? 0L : dish.getReviewCount();
        return reviewCount * 100 + avgRating.multiply(BigDecimal.TEN)
                .setScale(0, RoundingMode.HALF_UP).doubleValue();
    }


}
