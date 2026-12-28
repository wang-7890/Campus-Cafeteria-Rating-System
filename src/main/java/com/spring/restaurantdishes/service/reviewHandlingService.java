package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.model.DTO.AdminGetReviews;
import com.spring.restaurantdishes.model.DTO.AuditReviewRequest;
import com.spring.restaurantdishes.model.DTO.ReplyRequest;
import com.spring.restaurantdishes.model.DTO.reportReviewRequest;
import com.spring.restaurantdishes.model.DataBase.ReviewReply;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.vo.AdminReviewItem;
import com.spring.restaurantdishes.model.vo.ReviewReplyItem;

import java.util.List;
import java.util.Map;

public interface reviewHandlingService {
    //8.1评价举报
    Result<Map<String, Long>> report(Long reviewId, reportReviewRequest request,Long userId);

    Result<List<ReviewReplyItem>> getReplies(Long reviewId);

    Result<Map<String, Long>> reply(Long reviewId, Long userId, String role, ReplyRequest request);

    //8.4 管理员分页查询评价
    PageBean<AdminReviewItem> getAdminReviews(AdminGetReviews request);

    //8.5 审核评价
    Void audit(Long reviewId, Long adminId, AuditReviewRequest request);
}
