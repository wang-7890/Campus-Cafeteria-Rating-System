package com.spring.restaurantdishes.service.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.spring.restaurantdishes.Mapper.*;
import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.AdminGetReviews;
import com.spring.restaurantdishes.model.DTO.AuditReviewRequest;
import com.spring.restaurantdishes.model.DTO.ReplyRequest;
import com.spring.restaurantdishes.model.DTO.ReportReviewRequest;
import com.spring.restaurantdishes.model.DataBase.*;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.enums.reportStatus;
import com.spring.restaurantdishes.model.enums.reviewStatus;
import com.spring.restaurantdishes.model.VO.AdminReviewItem;
import com.spring.restaurantdishes.model.VO.ReviewReplyItem;
import com.spring.restaurantdishes.service.reviewHandlingService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
public class reviewHandlingServiceImpl implements reviewHandlingService {

    @Autowired
    private ReviewMapper reviewMapper;
    @Autowired
    private ReviewReportMapper reviewReportMapper;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private userMapper userMapper;
    @Autowired
    private NotificationMapper notificationMapper;
    @Autowired
    private ReviewReplyMapper reviewReplyMapper;
    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private WindowStaffMapper windowStaffMapper;
    @Autowired
    private AuditLogMapper auditLogMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private com.spring.restaurantdishes.service.KnowledgeAsyncService knowledgeAsyncService;
    @Autowired
    private com.spring.restaurantdishes.service.ReviewAiAsyncService reviewAiAsyncService;

    private static final String HOT_DISHES_KEY = "canteen:hot:dishes";

    /**
     * 8.1 举报评价：只举报公开且未删除的他人评价；
     * 同一用户对同一评价存在待处理举报时返回 409；
     * 举报记录与管理员待办通知在同一事务写入。
     */
    @Override
    public Result<Map<String, Long>> report(Long reviewId, ReportReviewRequest request, Long userId) {
        // description 可空：先判空再 strip；OTHER 时必填且最少 2 字（上界 300 由 @Size 兜住）
        String description = request.getDescription() == null ? "" : request.getDescription().strip();
        if ("OTHER".equals(request.getReasonType()) && description.length() < 2) {
            throw new BizException("选择OTHER时补充说明必填，最少2字", 400);
        }

        // 只能举报当前公开且未删除的评价（HIDDEN 也返回 404，不暴露隐藏状态）
        Review review = reviewMapper.selectOneById(reviewId);
        if (review == null || review.getStatus() != reviewStatus.VISIBLE) {
            throw new BizException("评价不存在", 404);
        }
        if (Objects.equals(review.getUserId(), userId)) {
            throw new BizException("不能举报自己的评价", 400);
        }

        // 同一用户同一评价存在待处理举报 → 409
        if (reviewReportMapper.count(reviewId, userId) > 0) {
            throw new BizException("你已举报过该评价，请等待处理", 409);
        }

        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        try {
            return transactionTemplate.execute(status -> {
                ReviewReport report = new ReviewReport();
                report.setReviewId(reviewId);
                report.setDescription(description);
                report.setReporterId(userId);
                report.setStatus(reportStatus.PENDING);
                report.setReasonType(request.getReasonType());
                reviewReportMapper.insert(report);

                List<User> admins = userMapper.selectListByQuery(
                        QueryWrapper.create().where(User::getRole).eq("ADMIN"));
                for (User admin : admins) {
                    Notification notice = new Notification();
                    notice.setRecipientId(admin.getId());
                    notice.setType("REVIEW_AUDIT");
                    notice.setTitle("新的评价举报待处理");
                    notice.setContent("举报类型：" + request.getReasonType());
                    notice.setBizType("REPORT");
                    notice.setBizId(report.getId());
                    notificationMapper.insert(notice);
                }
                return Result.success(Map.of("reportId", report.getId()));
            });
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw new BizException("你已举报过该评价，请等待处理", 409);
        }
    }

    @Override
    public Result<List<ReviewReplyItem>> getReplies(Long reviewId) {
        Review review = reviewMapper.selectOneById(reviewId);
        if (review == null) {
            throw new BizException("评价不存在", 404);
        }

        if (review.getStatus() != reviewStatus.VISIBLE) {
            Map<String, Object> claims = threadLocalUtils.get();
            Long userId = claims == null ? null : (Long) claims.get("userId");
            String role = claims == null ? null : (String) claims.get("role");
            if (userId == null || (!userId.equals(review.getUserId()) && !"ADMIN".equals(role))) {
                throw new BizException("无权查看该评价的回复", 403);
            }
        }
        return Result.success(reviewReplyMapper.selectReplies(reviewId));

    }

    @Override
    public Result<Map<String, Long>> reply(Long reviewId, Long userId, String role, ReplyRequest request) {
        String content = request.getContent().strip();
        if (content.length() < 2) {
            throw new BizException("content: 回复内容去首尾空格后需为2～500个字符", 400);
        }
        Review review = reviewMapper.selectOneById(reviewId);
        if (review == null || review.getStatus() != reviewStatus.VISIBLE) {
            throw new BizException("评价不存在", 404);
        }

        Dish dish = dishMapper.selectOneById(review.getDishId());
        if ("CANTEEN".equals(role)) {
            if (dish == null || dish.getWindowId() == null) {
                throw new BizException("菜品未绑定窗口，请联系管理员完成绑定", 409);
            }
            long authorized = windowStaffMapper.selectCountByQuery(QueryWrapper.create()
                    .where(WindowStaff::getUserId).eq(userId)
                    .and(WindowStaff::getWindowId).eq(dish.getWindowId()));
            if (authorized == 0) {
                throw new BizException("无权回复非授权窗口菜品的评价", 403);
            }

        }
        long duplicated = reviewReplyMapper.selectCountByQuery(QueryWrapper.create().where(ReviewReply::getReviewId).eq(reviewId)
                .and(ReviewReply::getReplierId).eq(userId).and(ReviewReply::getContent).eq(content));
        if (duplicated > 0) {
            throw new BizException("请勿重复提交相同内容的回复", 409);
        }
        ReviewReply reply = new ReviewReply();
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.execute(status -> {
                    // 与删除评价共用菜品锁，避免回复已删除但其向量 ID 未进入清理列表。
                    dishMapper.selectOneByQueryAs(QueryWrapper.create()
                            .where(Dish::getId).eq(review.getDishId()).forUpdate(), Dish.class);
                    Review current = reviewMapper.selectOneById(reviewId);
                    if (current == null || current.getStatus() != reviewStatus.VISIBLE) {
                        throw new BizException("评价不存在", 404);
                    }
                    reply.setReviewId(reviewId);
                    reply.setReplierId(userId);
                    reply.setReplierRole(role);
                    reply.setContent(content);
                    reviewReplyMapper.insert(reply);
                    return null;
                }
        );
        knowledgeAsyncService.syncReplyAfterCommit(reply.getId());
        try{
            Notification notice = new Notification();
            notice.setRecipientId(review.getUserId());
            notice.setType("REVIEW_REPLY");
            notice.setTitle("你的评价收到食堂回复");
            notice.setContent(content);
            notice.setBizType("REPLY");
            notice.setBizId(reply.getId());
            notificationMapper.insert(notice);


        }catch (Exception e){
            log.warn("回复通知发送失败, reviewId={}", reviewId, e);
        }
        return Result.success(Map.of("replyId", reply.getId()));
    }

    /**
     * 8.4 管理员分页查询评价
     */
    @Override
    public PageBean<AdminReviewItem> getAdminReviews(AdminGetReviews request) {
        int pageNum = request.getPage();
        int pageSize = request.getSize();
        String keyword = StringUtils.hasText(request.getKeyword())
                ? request.getKeyword().strip() : null;

        long total = reviewMapper.countAdminReviews(keyword, request.getStatus(),
                request.getReportStatus(), request.getCanteenId(), request.getWindowId(),
                request.getStartDate(), request.getEndDate());
        List<AdminReviewItem> list = reviewMapper.pageAdminReviews(keyword, request.getStatus(),
                request.getReportStatus(), request.getCanteenId(), request.getWindowId(),
                request.getStartDate(), request.getEndDate(),
                (pageNum - 1) * pageSize, pageSize);

        PageBean<AdminReviewItem> pageBean = new PageBean<>();
        pageBean.setList(list);
        pageBean.setPage(pageNum);
        pageBean.setSize(pageSize);
        pageBean.setTotal(total);
        pageBean.setPages(total == 0 ? 0 : (total + pageSize - 1) / pageSize);
        return pageBean;
    }

    /**
     * 8.5 审核评价：状态条件更新（并发安全，行数为 0 即状态不匹配 409）；
     * 评价状态变更 + 举报办结 + 统计重算 + 审计日志同事务；
     * 缓存清理、热门榜同步、作者通知在提交后执行（数据库设计文档 v2 6.2）。
     */
    @Override
    public Void audit(Long reviewId, Long adminId, AuditReviewRequest request) {
        Review target = reviewMapper.selectOneById(reviewId);
        if (target == null) {
            throw new BizException("评价不存在", 404);
        }

        boolean hide = "HIDE".equals(request.getAction());
        String reason = request.getReason() == null ? "" : request.getReason().strip();
        if (hide && reason.length() < 2) {
            throw new BizException("隐藏评价时审核原因必填，最少2字", 400);
        }

        // reportIds 必须都属于该评价，否则 400
        List<Long> reportIds = request.getReportIds();
        if (reportIds != null && !reportIds.isEmpty()) {
            long matched = reviewReportMapper.selectCountByQuery(QueryWrapper.create()
                    .where(ReviewReport::getReviewId).eq(reviewId)
                    .and(ReviewReport::getId).in(reportIds));
            if (matched != reportIds.size()) {
                throw new BizException("举报不属于该评价", 400);
            }
        }

        reviewStatus targetStatus = hide ? reviewStatus.HIDDEN : reviewStatus.VISIBLE;
        reviewStatus expectedStatus = hide ? reviewStatus.VISIBLE : reviewStatus.HIDDEN;

        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.executeWithoutResult(status -> {
            Review update = new Review();
            update.setStatus(targetStatus);
            update.setAuditMessage(reason);
            int rows = reviewMapper.updateByQuery(update, QueryWrapper.create()
                    .where(Review::getId).eq(reviewId)
                    .and(Review::getStatus).eq(expectedStatus));
            if (rows == 0) {
                throw new BizException(hide ? "该评价已被隐藏" : "该评价已是公开状态", 409);
            }

            // 同步办结指定举报（仅待处理的置为 RESOLVED）
            if (reportIds != null && !reportIds.isEmpty()) {
                ReviewReport resolved = new ReviewReport();
                resolved.setStatus(reportStatus.RESOLVED);
                reviewReportMapper.updateByQuery(resolved, QueryWrapper.create()
                        .where(ReviewReport::getId).in(reportIds)
                        .and(ReviewReport::getReviewId).eq(reviewId)
                        .and(ReviewReport::getStatus).eq(reportStatus.PENDING));
            }

            // 隐藏/恢复都重算菜品统计（只聚合 VISIBLE，方向自动正确）
            dishMapper.recomputeReviewStats(target.getDishId());

            User admin = userMapper.selectOneById(adminId);
            AuditLog auditLog = new AuditLog();
            auditLog.setOperatorId(adminId);
            auditLog.setOperatorNickname(admin == null ? "" : admin.getNickname());
            auditLog.setAction(hide ? "REVIEW_HIDE" : "REVIEW_RESTORE");
            auditLog.setTargetType("REVIEW");
            auditLog.setTargetId(reviewId);
            auditLog.setReason(reason);
            auditLogMapper.insert(auditLog);
        });

        // 提交后：清缓存 + 热门榜按最新统计覆盖
        try {
            stringRedisTemplate.delete("canteen:dish:detail:" + target.getDishId());
            stringRedisTemplate.delete("canteen:ai:summary:" + target.getDishId());
        } catch (Exception e) {
            log.warn("审核后缓存清理失败, reviewId={}", reviewId, e);
        }
        syncHotDishes(target.getDishId());
        knowledgeAsyncService.syncReviewAfterCommit(reviewId);
        reviewAiAsyncService.analyzeAfterCommit(reviewId);
        reviewReplyMapper.selectListByQuery(QueryWrapper.create()
                        .where(ReviewReply::getReviewId).eq(reviewId))
                .forEach(reply -> knowledgeAsyncService.syncReplyAfterCommit(reply.getId()));

        // 隐藏时通知评价作者（不公开举报人信息），失败只告警
        if (hide) {
            try {
                Notification notice = new Notification();
                notice.setRecipientId(target.getUserId());
                notice.setType("REVIEW_AUDIT");
                notice.setTitle("你的评价已被隐藏");
                notice.setContent("原因：" + reason);
                notice.setBizType("REVIEW");
                notice.setBizId(reviewId);
                notificationMapper.insert(notice);
            } catch (Exception e) {
                log.warn("审核通知发送失败, reviewId={}", reviewId, e);
            }
        }
        return null;
    }

    /**
     * 按最新统计覆盖热门榜 score（ZADD，不用 ZINCRBY）；key 缺失时先全量初始化。
     * 与 ReviewServiceImpl.syncHotDishes 同款，暂各自持有。
     */
    private void syncHotDishes(Long dishId) {
        try {
            Dish dish = dishMapper.selectOneById(dishId);
            if (dish == null || !Integer.valueOf(1).equals(dish.getStatus())) {
                return;
            }
            if (!stringRedisTemplate.hasKey(HOT_DISHES_KEY)) {
                List<Dish> dishes = dishMapper.selectListByQueryAs(
                        QueryWrapper.create().where(Dish::getStatus).eq(1), Dish.class);
                for (Dish d : dishes) {
                    stringRedisTemplate.opsForZSet()
                            .add(HOT_DISHES_KEY, String.valueOf(d.getId()), hotScore(d));
                }
                return;
            }
            stringRedisTemplate.opsForZSet()
                    .add(HOT_DISHES_KEY, String.valueOf(dishId), hotScore(dish));
        } catch (Exception e) {
            log.warn("热门榜同步失败, dishId={}, 需依赖后续全量重建恢复", dishId, e);
        }
    }

    private double hotScore(Dish dish) {
        BigDecimal avgRating = dish.getAvgRating() == null ? BigDecimal.ZERO : dish.getAvgRating();
        long reviewCount = dish.getReviewCount() == null ? 0L : dish.getReviewCount();
        return reviewCount * 100 + avgRating.multiply(BigDecimal.TEN)
                .setScale(0, RoundingMode.HALF_UP).doubleValue();
    }
}
