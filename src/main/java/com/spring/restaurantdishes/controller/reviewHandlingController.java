package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.AdminGetReviews;
import com.spring.restaurantdishes.model.DTO.AuditReviewRequest;
import com.spring.restaurantdishes.model.DTO.ReplyRequest;
import com.spring.restaurantdishes.model.DTO.reportReviewRequest;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.AdminReviewItem;
import com.spring.restaurantdishes.model.VO.ReviewReplyItem;
import com.spring.restaurantdishes.service.reviewHandlingService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 评价举报、回复与审核（8.1～8.5）。
 * 业务错误统一抛 BizException 由 GlobalExceptionHandler 处理；本层只做参数绑定和入口权限。
 */
@RestController
@RequestMapping("/api")
public class reviewHandlingController {

    @Autowired
    private reviewHandlingService reviewHandlingService;

    //8.1举报评价
    @PostMapping("/reviews/{id}/reports")
    public Result<Map<String, Long>> reportReviews(@PathVariable("id") Long reviewId,
                                                   @Validated @RequestBody reportReviewRequest request) {
        Map<String, Object> claims = threadLocalUtils.get();
        if (!"USER".equals(claims.get("role"))) {
            throw new BizException("仅普通用户可以举报", 403);
        }
        Long userId = (Long) claims.get("userId");
        return reviewHandlingService.report(reviewId, request, userId);
    }

    //8.2查询评价回复
    @GetMapping("/reviews/{id}/replies")
    public Result<List<ReviewReplyItem>> getReplies(@PathVariable("id") Long reviewId) {
        return reviewHandlingService.getReplies(reviewId);
    }

    //8.3发表食堂回复
    @PostMapping("/reviews/{id}/replies")
    public Result<Map<String, Long>> replyReview(@PathVariable("id") Long reviewId,
                                                 @Validated @RequestBody ReplyRequest request) {
        Map<String, Object> claims = threadLocalUtils.get();
        String role = (String) claims.get("role");
        if (!"CANTEEN".equals(role) && !"ADMIN".equals(role)) {
            throw new BizException("仅食堂工作人员或管理员可以回复", 403);
        }
        Long userId = (Long) claims.get("userId");
        return reviewHandlingService.reply(reviewId, userId, role, request);
    }

    //8.4管理员分页查询评价
    @GetMapping("/admin/reviews")
    public Result<PageBean<AdminReviewItem>> adminReviews(@Validated @ModelAttribute AdminGetReviews request) {
        Long adminId = requireAdmin();
        return Result.success(reviewHandlingService.getAdminReviews(request));
    }

    //8.5审核评价
    @PutMapping("/admin/reviews/{id}/audit")
    public Result<Void> auditReview(@PathVariable("id") Long reviewId,
                                    @Validated @RequestBody AuditReviewRequest request) {
        Long adminId = requireAdmin();
        reviewHandlingService.audit(reviewId, adminId, request);
        return Result.successMessage("审核成功");
    }

    private Long requireAdmin() {
        Map<String, Object> claims = threadLocalUtils.get();
        if (claims == null || !"ADMIN".equals(claims.get("role"))) {
            throw new BizException("无管理员权限", 403);
        }
        return (Long) claims.get("userId");
    }
}
