package com.spring.restaurantdishes.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.spring.restaurantdishes.Mapper.*;
import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.*;
import com.spring.restaurantdishes.model.DataBase.DishSupply;
import com.spring.restaurantdishes.model.DataBase.Review;
import com.spring.restaurantdishes.model.VO.*;
import com.spring.restaurantdishes.model.DTO.DishDetailPage;
import com.spring.restaurantdishes.model.DataBase.Dish;
import com.spring.restaurantdishes.model.DataBase.ReviewReply;
import com.spring.restaurantdishes.model.DTO.DishPage;
import com.spring.restaurantdishes.model.enums.reviewStatus;
import com.spring.restaurantdishes.service.DishService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


@Slf4j
@Service
public class DishServiceImpl implements DishService {

    private static final String HOT_DISHES_KEY = "canteen:hot:dishes";

    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private ReviewMapper reviewMapper;
    @Autowired
    private DishSupplyMapper dishSupplyMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ReviewTagMapper reviewTagMapper;
    @Autowired
    private ReviewReplyMapper reviewReplyMapper;

    @Override
    public PageBean<DishListItem> pageDishes(DishPage dishPage) {
        Integer pageNum = dishPage.getPage();
        Integer pageSize = dishPage.getSize();

        QueryWrapper wrapper = QueryWrapper.create().where(Dish::getStatus).eq(1);

        if(StringUtils.hasText(dishPage.getKeyword())){
            wrapper.and(Dish::getName).like(dishPage.getKeyword().trim());
        }
        if (StringUtils.hasText(dishPage.getCanteenName())){
            wrapper.and(Dish::getCanteenName).eq(dishPage.getCanteenName().trim());
        }
        if (StringUtils.hasText(dishPage.getCategory())){
            wrapper.and(Dish::getCategory).eq(dishPage.getCategory().trim());
        }
        if (dishPage.getMaxPrice() != null) {
            wrapper.and(Dish::getPrice).le(dishPage.getMaxPrice());
        }
        // 供应状态筛选（接口文档 4.1）：以当日 ALL_DAY/当前餐段的售罄名单为口径，无供应记录视为 AVAILABLE
        if (StringUtils.hasText(dishPage.getSupplyStatus())) {
            List<Long> soldOutIds = dishSupplyMapper.selectSoldOutDishIds(currentMealPeriod());
            if ("SOLD_OUT".equals(dishPage.getSupplyStatus())) {
                if (soldOutIds.isEmpty()) {
                    return emptyPage(pageNum, pageSize);
                }
                wrapper.and(Dish::getId).in(soldOutIds);
            } else if (!soldOutIds.isEmpty()) {
                wrapper.and(Dish::getId).notIn(soldOutIds);
            }
        }

        String sort = dishPage.getSort();
        switch (sort) {
            case "rating":
                wrapper.orderBy(Dish::getAvgRating, false)
                        .orderBy(Dish::getReviewCount, false)
                        .orderBy(Dish::getId, false);
                break;
            case "reviewCount":
                wrapper.orderBy(Dish::getReviewCount,false)
                        .orderBy(Dish::getAvgRating,false)
                        .orderBy(Dish::getId,false);
                break;
            case "newest":
            default:
                wrapper.orderBy(Dish::getCreatedAt,false)
                        .orderBy(Dish::getId,false);
                break;
        }

        Page<DishListItem> flexPage = dishMapper.paginateAs(pageNum,pageSize,wrapper, DishListItem.class);

        PageBean<DishListItem> result = new PageBean<>();

        result.setList(flexPage.getRecords());
        result.setPage(flexPage.getPageNumber());
        result.setSize(flexPage.getPageSize());
        result.setTotal(flexPage.getTotalRow());
        result.setPages(flexPage.getTotalPage());

        return result;
    }

    private PageBean<DishListItem> emptyPage(int pageNum, int pageSize) {
        PageBean<DishListItem> empty = new PageBean<>();
        empty.setList(List.of());
        empty.setPage(pageNum);
        empty.setSize(pageSize);
        empty.setTotal(0L);
        empty.setPages(0);
        return empty;
    }

    @Override
    public List<DishListItem> Hotdishes(Number limit) {
        int size = limit == null ? 10 : limit.intValue();
        QueryWrapper queryWrapper = QueryWrapper.create().where(Dish::getStatus).eq(1);
        queryWrapper.orderBy(Dish::getReviewCount,false)
                .orderBy(Dish::getAvgRating,false)
                .orderBy(Dish::getId,false)
                .limit(size);
        List<DishListItem> databaseResult = dishMapper.selectListByQueryAs(queryWrapper, DishListItem.class);

        try {
            if (!stringRedisTemplate.hasKey(HOT_DISHES_KEY)) {
                rebuildHotList();
            }
            Set<String> ids = stringRedisTemplate.opsForZSet().reverseRange(HOT_DISHES_KEY, 0, size - 1L);
            if (ids != null && !ids.isEmpty()) {
                List<Long> orderedIds = ids.stream().map(Long::valueOf).toList();
                List<DishListItem> dishes = dishMapper.selectListByQueryAs(QueryWrapper.create()
                        .where(Dish::getStatus).eq(1).and(Dish::getId).in(orderedIds), DishListItem.class);
                Map<Long, DishListItem> byId = new java.util.HashMap<>();
                dishes.forEach(dish -> byId.put(dish.getId(), dish));
                List<DishListItem> cachedResult = orderedIds.stream().map(byId::get)
                        .filter(java.util.Objects::nonNull).toList();
                // 缓存条目不足说明可能存在下架或脏数据，回源保证结果完整。
                if (cachedResult.size() == databaseResult.size()) {
                    return cachedResult;
                }
            }
        } catch (Exception exception) {
            log.warn("热门榜 Redis 操作失败，本次直接返回 PostgreSQL 查询结果", exception);
        }
        return databaseResult;
    }
    @Override
    public void syncNewDishHotList(Dish dish){
        try{
            if (stringRedisTemplate.hasKey(HOT_DISHES_KEY)){
                stringRedisTemplate.opsForZSet().add(
                        HOT_DISHES_KEY,String.valueOf(dish.getId()),
                        hotScore(dish)
                );
            }else {
                rebuildHotList();
            }
        }catch (Exception exception){
            log.warn("新增菜品热门榜同步失败, dishId={}", dish.getId(), exception);
        }
    }
    //获取菜品扩展信息
    @Override
    public Result<DishExtensionInfo> extraDishInfo(Long dishId) {
        Dish dish = dishMapper.selectOneById(dishId);
        if (dish == null || dish.getStatus() == 0) {
            throw new BizException("菜品不存在或已下架", 404);
        }
        DishExtensionInfo dishExtensionInfo = new DishExtensionInfo();
        dishExtensionInfo.setDishId(dishId);
        dishExtensionInfo.setCanteenId(dish.getCanteenId());
        dishExtensionInfo.setWindowId(dish.getWindowId());

        // 供应状态：取当日 ALL_DAY 或当前餐段的供应记录，无记录视为 AVAILABLE
        DishSupply supply = dishSupplyMapper.selectOneByQuery(
                QueryWrapper.create()
                        .where(DishSupply::getDishId).eq(dishId)
                        .and(DishSupply::getSupplyDate).eq(LocalDate.now())
                        .and(DishSupply::getMealPeriod).in("ALL_DAY", currentMealPeriod()));
        dishExtensionInfo.setSupplyStatus(supply == null ? "AVAILABLE" : supply.getSupplyStatus().name());

        // 多维度均分：仅统计 VISIBLE 评价
        Map<String, BigDecimal> avgMap = reviewMapper.calculateAvg(dishId);
        dishExtensionInfo.setTasteAvg(avgMap.get("tasteAvg"));
        dishExtensionInfo.setPortionAvg(avgMap.get("portionAvg"));
        dishExtensionInfo.setValueAvg(avgMap.get("valueAvg"));

        // 高频标签：该菜 VISIBLE 评价的标签按频次取前 5
        dishExtensionInfo.setCommonTags(reviewTagMapper.selectCommonTags(dishId));
        return Result.success(dishExtensionInfo);
    }

    @Override
    public Result<ReviewExtensionInfo> extraReviewInfo(Long reviewId) {
        Review review = reviewMapper.selectOneById(reviewId);
        if (review == null) {
            throw new BizException("评价不存在", 404);
        }
        // HIDDEN 评价仅作者或管理员可查看（接口文档 4.4.1）；本接口公开，claims 可能为 null（未登录）
        if (review.getStatus() != reviewStatus.VISIBLE) {
            Map<String, Object> claims = threadLocalUtils.get();
            Long userId = claims == null ? null : (Long) claims.get("userId");
            String role = claims == null ? null : (String) claims.get("role");
            boolean allowed = userId != null
                    && (userId.equals(review.getUserId()) || "ADMIN".equals(role));
            if (!allowed) {
                throw new BizException("无权查看该评价", 403);
            }
        }
        ReviewExtensionInfo reviewExtensionInfo = new ReviewExtensionInfo();
        reviewExtensionInfo.setReviewId(review.getId());
        reviewExtensionInfo.setTasteRating(review.getTasteRating());
        reviewExtensionInfo.setPortionRating(review.getPortionRating());
        reviewExtensionInfo.setValueRating(review.getValueRating());
        reviewExtensionInfo.setTags(reviewTagMapper.selectTagsByReviewId(review.getId()));
        reviewExtensionInfo.setReplyCount(reviewReplyMapper.selectCountByQuery(
                QueryWrapper.create().where(ReviewReply::getReviewId).eq(review.getId())));
        return Result.success(reviewExtensionInfo);
    }



    @Override
    public Result DishDetail(Number id) {
        try {
            String cacheJson = stringRedisTemplate.opsForValue().get("canteen:dish:detail:"+id);
            if(cacheJson!=null){
                DishDetail cached = objectMapper.readValue(cacheJson, DishDetail.class);
                if(cached!=null){
                    return Result.success(cached);
                }
            }
        } catch (JsonProcessingException | org.springframework.dao.DataAccessException e) {
            log.warn("菜品详情缓存读取失败，dishId ={},回源数据库",id,e);
        }

        QueryWrapper wrapper = QueryWrapper.create().where(Dish::getId).eq(id).and(Dish::getStatus).eq(1);
        DishDetail dishDetail = dishMapper.selectOneByQueryAs(wrapper, DishDetail.class);
        if (dishDetail == null) {
            throw new BizException("菜品不存在或已下架", 404);
        }
        try {
            stringRedisTemplate.opsForValue().set("canteen:dish:detail:" + id,objectMapper.writeValueAsString(dishDetail),Duration.ofSeconds(1800));
        } catch (JsonProcessingException | org.springframework.dao.DataAccessException e) {
            log.warn("菜品详情缓存读取失败，dishId ={},回源数据库",id,e);
        }
        return Result.success(dishDetail);
    }

    @Override
    public Result<PageBean<ReviewItem>> getDishReviews(DishDetailPage dishDetailPage, Long id) {
        Integer pageNum = dishDetailPage.getPage();
        Integer pageSize = dishDetailPage.getSize();
        //查询条件
        QueryWrapper queryWrapper = QueryWrapper.create().where(Dish::getId).eq(id);
        Dish dish = dishMapper.selectOneByQueryAs(queryWrapper, Dish.class);
        if(dish == null || dish.getStatus() == 0){
            throw new BizException("菜品不存在或已下架", 404);
        }
        // 公开口径：列表与总数共用同一条件（VISIBLE + 可选标签筛选），total 才能对上
        String tag = StringUtils.hasText(dishDetailPage.getTag())
                ? dishDetailPage.getTag().strip() : null;
        Long total = reviewMapper.countVisibleByDishId(id, tag);

        List<ReviewItem> items = reviewMapper.pageReviewItems(id, tag,
                dishDetailPage.getDimension(), (pageNum-1)*pageSize, pageSize);
        PageBean<ReviewItem> bean = new PageBean<>();
        bean.setList(items);
        bean.setPage(pageNum);
        bean.setSize(pageSize);
        bean.setTotal(total);
        bean.setPages(total == 0 ? 0 : (int)((total + pageSize - 1)/pageSize));
        return Result.success(bean);

    }
    // 当前餐段：供菜品供应状态查询使用（切点按接口文档餐段定义调整）
    private String currentMealPeriod() {
        int hour = LocalTime.now().getHour();
        if (hour < 10) {
            return "BREAKFAST";
        }
        if (hour < 15) {
            return "LUNCH";
        }
        return "DINNER";
    }

    private void rebuildHotList() {
        try {
            QueryWrapper wrapper = QueryWrapper.create().where(Dish::getStatus).eq(1);
            List<Dish> dishes = dishMapper.selectListByQueryAs(wrapper, Dish.class);
            Set<ZSetOperations.TypedTuple<String>> tuples = new HashSet<>();
            for (Dish dish : dishes) {
                tuples.add(ZSetOperations.TypedTuple.of(
                        String.valueOf(dish.getId()), hotScore(dish)));
            }
            stringRedisTemplate.opsForZSet().add(HOT_DISHES_KEY, tuples);
        } catch (Exception exception) {
            log.warn("热门榜懒重建失败, 本次直接返回PostgreSQL查询结果", exception);
        }
    }

    /**
     * 热度分 = 评价数 × 100 + round(平均分 × 10)（数据库文档 6.3）
     */
    private double hotScore(Dish dish) {
        BigDecimal avgRating = dish.getAvgRating() == null ? BigDecimal.ZERO : dish.getAvgRating();
        long reviewCount = dish.getReviewCount() == null ? 0L : dish.getReviewCount();
        return reviewCount * 100 + avgRating.multiply(BigDecimal.TEN)
                .setScale(0, RoundingMode.HALF_UP).doubleValue();
    }

}
