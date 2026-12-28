package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.model.vo.MyReviewItem;
import com.spring.restaurantdishes.model.vo.MyReviewExtensionInfo;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.DTO.MyReviewsRequest;
import com.spring.restaurantdishes.model.DTO.ReviewRequest;
import com.spring.restaurantdishes.model.DTO.UpdateReviewRequest;
import com.spring.restaurantdishes.model.Result;

import java.util.Map;

public interface ReviewService {


    Result<Void> update(Long userId, Long reviewId, UpdateReviewRequest request);

    Result<Void> deleteComment(Long reviewId, Long userId, String role);

    Result<PageBean<MyReviewItem>> getMyReviews(MyReviewsRequest request, Long userId);

    Result<Map<String, Long>> createReview(ReviewRequest request, Long dishId,Long userId);

    Result<MyReviewExtensionInfo> myReviewExtension(Long reviewId, Long userId);
}
