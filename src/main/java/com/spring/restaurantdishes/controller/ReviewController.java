package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.model.VO.MyReviewExtensionInfo;
import com.spring.restaurantdishes.model.VO.MyReviewItem;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.DTO.MyReviewsRequest;
import com.spring.restaurantdishes.model.DTO.ReviewRequest;
import com.spring.restaurantdishes.model.DTO.UpdateReviewRequest;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.service.ReviewService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 评价接口（5.1～5.4.1）。
 * 业务错误统一由 Service 抛 BizException，GlobalExceptionHandler 转对应 HTTP 状态码；
 * 本层只负责参数绑定和 ThreadLocal 取用户，不再包 ResponseEntity。
 */
@RestController
@RequestMapping("/api")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/dishes/{id}/reviews")
    public Result<Map<String, Long>> createReview(@PathVariable("id") Long dishId,
                                                  @Validated @RequestBody ReviewRequest request) {
        Long userId = currentUserId();
        return reviewService.createReview(request, dishId, userId);
    }

    @PutMapping("/reviews/{id}")
    public Result<Void> updateReview(@PathVariable("id") Long reviewId,
                                     @Validated @RequestBody UpdateReviewRequest request) {
        Long userId = currentUserId();
        return reviewService.update(userId, reviewId, request);
    }

    @DeleteMapping("/reviews/{id}")
    public Result<Void> deleteReview(@PathVariable("id") Long reviewId) {
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        String role = (String) claims.get("role");
        return reviewService.deleteComment(reviewId, userId, role);
    }

    @GetMapping("/users/me/reviews")
    public Result<PageBean<MyReviewItem>> myReviews(@Validated @ModelAttribute MyReviewsRequest request) {
        Long userId = currentUserId();
        return reviewService.getMyReviews(request, userId);
    }

    @GetMapping("/users/me/reviews/{id}/extension")
    public Result<MyReviewExtensionInfo> myReviewExtension(@PathVariable("id") Long reviewId) {
        Long userId = currentUserId();
        return reviewService.myReviewExtension(reviewId, userId);
    }

    private Long currentUserId() {
        Map<String, Object> claims = threadLocalUtils.get();
        return (Long) claims.get("userId");
    }
}
