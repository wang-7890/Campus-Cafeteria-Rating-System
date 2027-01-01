package com.spring.restaurantdishes.service.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.spring.restaurantdishes.Mapper.DishMapper;
import com.spring.restaurantdishes.Mapper.ReviewMapper;
import com.spring.restaurantdishes.Mapper.ReviewReplyMapper;
import com.spring.restaurantdishes.Mapper.ReviewReportMapper;
import com.spring.restaurantdishes.Mapper.ReviewTagMapper;
import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DataBase.*;
import com.spring.restaurantdishes.model.enums.reviewStatus;
import com.spring.restaurantdishes.model.VO.MyReviewExtensionInfo;
import com.spring.restaurantdishes.model.VO.MyReviewItem;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.DTO.MyReviewsRequest;
import com.spring.restaurantdishes.model.DTO.ReviewRequest;
import com.spring.restaurantdishes.model.DTO.UpdateReviewRequest;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.DataBase.Review;
import com.spring.restaurantdishes.service.ReviewService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 评价接口（接口文档 5.1 发表评价、5.2 修改评价、5.3 删除评价、5.4 查询我的评价）
 * 通用模式：事务内锁菜品行并完成数据库操作，事务提交后删除菜品详情缓存 + 覆盖写热门榜
 */
@Slf4j
@Service
public class ReviewServiceImpl implements ReviewService {

    private static final String DISH_DETAIL_CACHE_PREFIX = "canteen:dish:detail:";
    private static final String HOT_DISHES_KEY = "canteen:hot:dishes";

    private static final String CONTENT_INVALID_MESSAGE = "content: 评价内容去首尾空格后需为2～500个字符";
    private static final String DISH_NOT_FOUND_MESSAGE = "菜品不存在或已下架";
    private static final String DUPLICATE_REVIEW_MESSAGE = "你已经评价过该菜品，可以修改原评价";

    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private ReviewMapper reviewMapper;
    @Autowired
    private ReviewTagMapper reviewTagMapper;
    @Autowired
    private ReviewReplyMapper reviewReplyMapper;
    @Autowired
    private ReviewReportMapper reviewReportMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private com.spring.restaurantdishes.service.KnowledgeAsyncService knowledgeAsyncService;
    @Autowired
    private com.spring.restaurantdishes.Mapper.TicketMapper ticketMapper;
    @Autowired
    private com.spring.restaurantdishes.service.ReviewAiAsyncService reviewAiAsyncService;
    @Autowired
    private com.spring.restaurantdishes.service.IssueWarningService issueWarningService;



    @Override
    public Result<Void> update(Long userId, Long reviewId, UpdateReviewRequest request) {
        Review re = reviewMapper.selectOneById(reviewId);
        if (re == null) {
            throw new BizException("评价不存在", 404);
        }
        if (!Objects.equals(re.getUserId(), userId)) {
            throw new BizException("尝试修改他人评价", 403);
        }

        // 内容去首尾空格后校验长度，与 5.1 保持一致（上界 500 由 @Size 兜住）
        String content = request.getContent() == null ? null : request.getContent().strip();
        if (content == null || content.length() < 2) {
            throw new BizException(CONTENT_INVALID_MESSAGE, 400);
        }

        List<String> tags = normalizeTags(request.getTags());
        if (tags == null) {
            throw new BizException("标签最多5个，每个1～15字", 400);
        }

        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        Result<Void> result = transactionTemplate.execute(status -> {
            // 锁定菜品行，防止并发修改评价时统计互相覆盖（菜品已下架不影响修改，允许为 null）
            lockDish(re.getDishId());

            int rows = reviewMapper.updateReview(reviewId, request.getRating(), content,
                    request.getTasteRating(), request.getPortionRating(), request.getValueRating());
            if (rows == 0) {
                // 兜底：评价在归属校验后被并发删除
                throw new BizException("评价不存在", 404);
            }

            // 标签全量删除重插（数据库设计文档 v2 3.7），同事务维护
            QueryWrapper tagWrapper = QueryWrapper.create().where(ReviewTag::getReviewId).eq(reviewId);
            reviewTagMapper.deleteByQuery(tagWrapper);
            insertTags(reviewId, tags);

            // 修改评分后重算统计（只聚合 VISIBLE；隐藏评价修改后不自动恢复公开）
            dishMapper.recomputeReviewStats(re.getDishId());

            return Result.successMessage("修改成功");
        });

        // 能走到这里说明事务已成功提交（错误分支都抛了异常），直接做提交后的缓存同步
        syncRedisAfterCommit(re.getDishId());
        knowledgeAsyncService.syncReviewAfterCommit(reviewId);
        reviewAiAsyncService.analyzeAfterCommit(reviewId);
        return result;
    }

    @Override
    public Result<Void> deleteComment(Long reviewId, Long userId, String role) {
        Review re = reviewMapper.selectOneById(reviewId);
        if (re == null) {
            throw new BizException("评价不存在", 404);
        }
        if (!Objects.equals(role, "ADMIN") && !Objects.equals(re.getUserId(), userId)) {
            throw new BizException("尝试删除他人评价", 403);
        }

        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        List<Long> replyIds = transactionTemplate.execute(status -> {
            // 回复和工单创建也使用同一把锁，保证回复 ID 收集与业务删除口径一致。
            lockDish(re.getDishId());
            long linkedTickets = ticketMapper.selectCountByQuery(QueryWrapper.create()
                    .where(Ticket::getReviewId).eq(reviewId));
            if (linkedTickets > 0) {
                throw new BizException("该评价已关联工单，不能删除", 409);
            }
            List<Long> ids = reviewReplyMapper.selectListByQuery(QueryWrapper.create()
                            .where(ReviewReply::getReviewId).eq(reviewId))
                    .stream().map(ReviewReply::getId).toList();
            reviewTagMapper.deleteByQuery(
                    QueryWrapper.create().where(ReviewTag::getReviewId).eq(reviewId));
            reviewReplyMapper.deleteByQuery(
                    QueryWrapper.create().where(ReviewReply::getReviewId).eq(reviewId));
            reviewReportMapper.deleteByQuery(
                    QueryWrapper.create().where(ReviewReport::getReviewId).eq(reviewId));
            if (reviewMapper.deleteById(reviewId) == 0) {
                throw new BizException("评价不存在", 404);
            }
            dishMapper.recomputeReviewStats(re.getDishId());
            return ids;
        });

        syncRedisAfterCommit(re.getDishId());
        try {
            issueWarningService.refreshForDish(re.getDishId());
        } catch (Exception e) {
            log.warn("删除后的 AI 预警刷新失败, dishId={}, 由定时校准补偿", re.getDishId(), e);
        }
        knowledgeAsyncService.deleteAfterCommit("REVIEW", reviewId);
        replyIds.forEach(id -> knowledgeAsyncService.deleteAfterCommit("REPLY", id));
        return Result.successMessage("删除成功");
    }

    /**
     * 查询我的评价（接口文档 5.4）
     * 只读分页查询：无事务、无锁；按创建时间倒序、创建时间相同时按 id 倒序；
     * 已下架菜品的历史评价仍返回（下架只改 status，dish 行仍在，JOIN 不受影响）。
     */
    @Override
    public Result<PageBean<MyReviewItem>> getMyReviews(MyReviewsRequest request, Long userId) {
        int pageNum = request.getPage();
        int pageSize = request.getSize();
        long total = reviewMapper.countByUserId(userId);
        List<MyReviewItem> reviewItemList = reviewMapper.getAllMyReviews(userId, (pageNum - 1) * pageSize, pageSize);

        PageBean<MyReviewItem> pageBean = new PageBean<>();
        pageBean.setList(reviewItemList);
        pageBean.setPage(pageNum);
        pageBean.setSize(pageSize);
        pageBean.setTotal(total);
        pageBean.setPages(total == 0 ? 0 : (total + pageSize - 1) / pageSize);

        return Result.success(pageBean);
    }

    @Override
    public Result<Map<String, Long>> createReview(ReviewRequest request, Long dishId, Long userId) {
        Dish dish = dishMapper.selectOneById(dishId);
        if (dish == null || dish.getStatus() == 0) {
            throw new BizException("菜品不存在或已下架", 404);
        }
        // content 去首尾空格后校验（接口文档 5.1：去空格后 2～500 字符，上界由 @Size 兜住）
        String content = request.getContent().strip();
        if (content.length() < 2) {
            throw new BizException(CONTENT_INVALID_MESSAGE, 400);
        }
        List<String> tags = normalizeTags(request.getTags());
        if (tags == null) {
            throw new BizException("标签最多5个，每个1～15字", 400);
        }

        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        Map<String, Long> result = transactionTemplate.execute(status -> {
            lockDish(dishId);
            // 重复评价预检必须在 insert 之前；并发兜底靠 uk_dish_user 唯一索引
            if (countReviewed(dishId, userId) > 0) {
                throw new BizException(DUPLICATE_REVIEW_MESSAGE, 409);
            }

            Review newReview = new Review();
            newReview.setDishId(dish.getId());
            newReview.setUserId(userId);
            newReview.setRating(request.getRating());
            newReview.setContent(content);
            newReview.setTasteRating(request.getTasteRating());
            newReview.setPortionRating(request.getPortionRating());
            newReview.setValueRating(request.getValueRating());
            newReview.setStatus(reviewStatus.VISIBLE);
            reviewMapper.insert(newReview);

            insertTags(newReview.getId(), tags);

            // 总评分/多维度均分/评价数量同事务重算（只聚合 VISIBLE）
            dishMapper.recomputeReviewStats(dish.getId());
            return Map.of("reviewId", newReview.getId());
        });
        syncRedisAfterCommit(dishId);
        knowledgeAsyncService.syncReviewAfterCommit(result.get("reviewId"));
        reviewAiAsyncService.analyzeAfterCommit(result.get("reviewId"));
        return Result.success(result);
    }

    private Dish lockDish(Long dishId) {
        QueryWrapper wrapper = QueryWrapper.create()
                .where(Dish::getId).eq(dishId)
                .forUpdate();
        return dishMapper.selectOneByQueryAs(wrapper, Dish.class);
    }

    private long countReviewed(Long dishId, Long userId) {
        QueryWrapper wrapper = QueryWrapper.create()
                .where(Review::getDishId).eq(dishId)
                .and(Review::getUserId).eq(userId);
        return reviewMapper.selectCountByQuery(wrapper);
    }

    /**
     * 我的评价扩展信息（接口文档 5.4.1）：仅评价作者可查
     */
    @Override
    public Result<MyReviewExtensionInfo> myReviewExtension(Long reviewId, Long userId) {
        Review re = reviewMapper.selectOneById(reviewId);
        if (re == null) {
            throw new BizException("评价不存在", 404);
        }
        if (!Objects.equals(re.getUserId(), userId)) {
            throw new BizException("尝试查询他人评价", 403);
        }
        MyReviewExtensionInfo info = new MyReviewExtensionInfo();
        info.setReviewId(reviewId);
        info.setStatus(re.getStatus().name());
        info.setAuditMessage(re.getAuditMessage());
        return Result.success(info);
    }


    /**
     * 标签规范化：strip、去空白元素、去重；超过 5 个或单个超过 15 字返回 null 表示校验失败
     */
    private List<String> normalizeTags(List<String> raw) {
        if (raw == null) {
            return List.of();
        }
        List<String> tags = raw.stream().filter(Objects::nonNull).map(String::strip)
                .filter(s -> !s.isEmpty()).distinct().toList();
        if (tags.size() > 5 || tags.stream().anyMatch(t -> t.length() > 15)) {
            return null;
        }
        return tags;
    }

    private void insertTags(Long reviewId, List<String> tags) {
        for (String tag : tags) {
            ReviewTag reviewTag = new ReviewTag();
            reviewTag.setReviewId(reviewId);
            reviewTag.setTag(tag);
            reviewTagMapper.insert(reviewTag);
        }
    }

    /**
     * 删除菜品详情缓存（让下次查询回源数据库），然后同步热门榜。
     * 两个动作各自兜住异常：详情缓存可以靠 TTL 兜底，榜单可以靠定时校准兜底。
     */
    private void syncRedisAfterCommit(Long dishId) {
        try {
            stringRedisTemplate.delete(DISH_DETAIL_CACHE_PREFIX + dishId);
            stringRedisTemplate.delete("canteen:ai:summary:"+ dishId);
        } catch (Exception exception) {
            log.warn("菜品详情缓存删除失败, dishId={}, 由缓存TTL兜底", dishId, exception);
        }
        syncHotDishes(dishId);
    }

    private void syncHotDishes(Long dishId) {
        try {
            // 重新查库，拿到刚重算过的 avg_rating / review_count
            Dish dish = dishMapper.selectOneById(dishId);
            if (dish == null || !Integer.valueOf(1).equals(dish.getStatus())) {
                return;
            }
            // 榜单 key 不存在时先按数据库全量初始化，避免只写入一个菜品形成残缺榜单
            if (!stringRedisTemplate.hasKey(HOT_DISHES_KEY)) {
                initHotDishes();
            }
            // ZADD 覆盖写入，不使用 ZINCRBY
            stringRedisTemplate.opsForZSet().add(
                    HOT_DISHES_KEY, String.valueOf(dishId), hotScore(dish));
        } catch (Exception exception) {
            log.error("热门榜同步失败, dishId={}, 需依赖后续全量重建恢复", dishId, exception);
        }
    }

    private void initHotDishes() {
        QueryWrapper wrapper = QueryWrapper.create().where(Dish::getStatus).eq(1);
        List<Dish> dishes = dishMapper.selectListByQueryAs(wrapper, Dish.class);
        for (Dish dish : dishes) {
            stringRedisTemplate.opsForZSet().add(
                    HOT_DISHES_KEY, String.valueOf(dish.getId()), hotScore(dish));
        }
    }

    /**
     * 热度分 = 评价数 × 100 + round(平均分 × 10)
     * 用 BigDecimal 保证 4.7 × 10 精确等于 47，而不是 46.999...
     */
    private double hotScore(Dish dish) {
        BigDecimal avgRating = dish.getAvgRating() == null ? BigDecimal.ZERO : dish.getAvgRating();
        long reviewCount = dish.getReviewCount() == null ? 0L : dish.getReviewCount();
        return reviewCount * 100 + avgRating.multiply(BigDecimal.TEN)
                .setScale(0, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
