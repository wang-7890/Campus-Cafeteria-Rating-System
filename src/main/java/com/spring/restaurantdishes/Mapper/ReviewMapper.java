package com.spring.restaurantdishes.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.spring.restaurantdishes.model.VO.AdminReviewItem;
import com.spring.restaurantdishes.model.VO.DishTrendDayVO;
import com.spring.restaurantdishes.model.VO.MyReviewItem;
import com.spring.restaurantdishes.model.VO.ReviewItem;
import com.spring.restaurantdishes.model.DataBase.Review;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
@Mapper
public interface ReviewMapper extends BaseMapper<Review> {

    /**
     * 公开评价总数（接口文档 4.4）：只统计 VISIBLE；tag 非空时只统计带该标签的评价
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM Review r " +
            "WHERE r.dish_id = #{dishId} AND r.status = 'VISIBLE' " +
            "<if test='tag != null'>AND EXISTS (SELECT 1 FROM review_tag t WHERE t.review_id = r.id AND t.tag = #{tag})</if> " +
            "</script>")
    long countVisibleByDishId(@Param("dishId") Long dishId, @Param("tag") String tag);

    /**
     * 公开评价分页（接口文档 4.4）：只查 VISIBLE 且未删除；
     * tag 筛选走 EXISTS（避免 JOIN 行重复导致分页错乱）；dimension=rating 按评分倒序，默认 latest 按时间倒序。
     */
    @Select("<script>" +
            "SELECT r.id, r.dish_id AS dishId, r.user_id AS userId, u.nickname, r.rating, r.content, " +
            "TO_CHAR(r.created_at, 'YYYY-MM-DD HH24:MI:SS') AS createdAt, " +
            "TO_CHAR(r.updated_at, 'YYYY-MM-DD HH24:MI:SS') AS updatedAt " +
            "FROM Review r JOIN \"user\" u ON u.id = r.user_id " +
            "WHERE r.dish_id = #{dishId} AND r.status = 'VISIBLE' " +
            "<if test='tag != null'>AND EXISTS (SELECT 1 FROM review_tag t WHERE t.review_id = r.id AND t.tag = #{tag})</if> " +
            "<choose>" +
            "<when test='dimension == \"rating\"'>ORDER BY r.rating DESC, r.created_at DESC, r.id DESC</when>" +
            "<otherwise>ORDER BY r.created_at DESC, r.id DESC</otherwise>" +
            "</choose> " +
            "LIMIT #{size} OFFSET #{offset}" +
            "</script>")
    List<ReviewItem> pageReviewItems(@Param("dishId") Long dishId, @Param("tag") String tag,
                                     @Param("dimension") String dimension,
                                     @Param("offset") int offset, @Param("size") int size);

    @Update("UPDATE Review SET rating = #{rating}, content = #{content}, " +
            "taste_rating = #{tasteRating}, portion_rating = #{portionRating}, value_rating = #{valueRating}, updated_at = CURRENT_TIMESTAMP " +
            "WHERE id = #{reviewId}")
    int updateReview(@Param("reviewId") Long reviewId,
                     @Param("rating") Integer rating,
                     @Param("content") String content,
                     @Param("tasteRating") Integer tasteRating,
                     @Param("portionRating") Integer portionRating,
                     @Param("valueRating") Integer valueRating);
    @Select("SELECT COUNT(*) FROM Review WHERE user_id = #{userId}")
    long countByUserId(@Param("userId") Long userId);

    @Select("SELECT r.id, r.dish_id AS dishId, r.user_id AS userId, usr.nickname, " +
            "d.name AS dishName, d.canteen_name AS canteenName, r.rating, r.content, " +
            "TO_CHAR(r.created_at, 'YYYY-MM-DD HH24:MI:SS') AS createdAt, " +
            "TO_CHAR(r.updated_at, 'YYYY-MM-DD HH24:MI:SS') AS updatedAt " +
            "FROM Review r " +
            "JOIN \"user\" usr ON usr.id = r.user_id " +
            "JOIN dish d ON d.id = r.dish_id " +
            "WHERE r.user_id = #{userId} " +
            "ORDER BY r.created_at DESC, r.id DESC " +
            "LIMIT #{size} OFFSET #{offset}")
    List<MyReviewItem> getAllMyReviews(@Param("userId") Long userId,
                                       @Param("offset") int offset,
                                       @Param("size") int size);
    @Select("SELECT COALESCE(AVG(taste_rating), 0) AS tasteAvg, COALESCE(AVG(portion_rating), 0) AS portionAvg, " +
            "COALESCE(AVG(value_rating), 0) AS valueAvg " +
            "FROM Review WHERE dish_id = #{dishId} AND status = 'VISIBLE'")
    Map<String,BigDecimal> calculateAvg(@Param("dishId") Long dishId);

    /**
     * 8.4 管理员分页查询评价的总数与列表：reportStatus 筛选"具有相应状态举报"的评价（EXISTS）；
     * 日期用范围条件（endDate 含当天），保持 created_at 索引可用。
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM Review r JOIN dish d ON d.id = r.dish_id " +
            "WHERE 1=1 " +
            "<if test='keyword != null'>AND (r.content LIKE CONCAT('%', #{keyword}, '%') OR d.name LIKE CONCAT('%', #{keyword}, '%'))</if> " +
            "<if test='status != null'>AND r.status = #{status}</if> " +
            "<if test='reportStatus != null'>AND EXISTS (SELECT 1 FROM review_report rp WHERE rp.review_id = r.id AND rp.status = #{reportStatus})</if> " +
            "<if test='canteenId != null'>AND d.canteen_id = #{canteenId}</if> " +
            "<if test='windowId != null'>AND d.window_id = #{windowId}</if> " +
            "<if test='startDate != null'>AND r.created_at &gt;= CAST(#{startDate} AS TIMESTAMP)</if> " +
            "<if test='endDate != null'>AND r.created_at &lt; CAST(#{endDate} AS TIMESTAMP) + INTERVAL '1 day'</if> " +
            "</script>")
    long countAdminReviews(@Param("keyword") String keyword,
                           @Param("status") String status,
                           @Param("reportStatus") String reportStatus,
                           @Param("canteenId") Long canteenId,
                           @Param("windowId") Long windowId,
                           @Param("startDate") String startDate,
                           @Param("endDate") String endDate);

    @Select("<script>" +
            "SELECT r.id, r.dish_id AS dishId, d.name AS dishName, r.user_id AS userId, u.nickname, " +
            "r.rating, r.content, r.status, r.audit_message AS auditMessage, " +
            "TO_CHAR(r.created_at, 'YYYY-MM-DD HH24:MI:SS') AS createdAt, " +
            "(SELECT COUNT(*) FROM review_report rp WHERE rp.review_id = r.id) AS reportCount, " +
            "(SELECT COUNT(*) FROM review_report rp WHERE rp.review_id = r.id AND rp.status = 'PENDING') AS pendingReportCount " +
            "FROM review r JOIN dish d ON d.id = r.dish_id JOIN \"user\" u ON u.id = r.user_id " +
            "WHERE 1=1 " +
            "<if test='keyword != null'>AND (r.content LIKE CONCAT('%', #{keyword}, '%') OR d.name LIKE CONCAT('%', #{keyword}, '%'))</if> " +
            "<if test='status != null'>AND r.status = #{status}</if> " +
            "<if test='reportStatus != null'>AND EXISTS (SELECT 1 FROM review_report rp WHERE rp.review_id = r.id AND rp.status = #{reportStatus})</if> " +
            "<if test='canteenId != null'>AND d.canteen_id = #{canteenId}</if> " +
            "<if test='windowId != null'>AND d.window_id = #{windowId}</if> " +
            "<if test='startDate != null'>AND r.created_at &gt;= CAST(#{startDate} AS TIMESTAMP)</if> " +
            "<if test='endDate != null'>AND r.created_at &lt; CAST(#{endDate} AS TIMESTAMP) + INTERVAL '1 day'</if> " +
            "ORDER BY r.created_at DESC, r.id DESC " +
            "LIMIT #{size} OFFSET #{offset}" +
            "</script>")
    List<AdminReviewItem> pageAdminReviews(@Param("keyword") String keyword,
                                           @Param("status") String status,
                                           @Param("reportStatus") String reportStatus,
                                           @Param("canteenId") Long canteenId,
                                           @Param("windowId") Long windowId,
                                           @Param("startDate") String startDate,
                                           @Param("endDate") String endDate,
                                           @Param("offset") int offset,
                                           @Param("size") int size);

    /**
     * 13.1 菜品评分趋势（PG 标准 SQL）：按自然日分组，只统计 VISIBLE 评价。
     * 维度评分允许部分评价未填，AVG 自动忽略 NULL；COALESCE 兜底无数据时各项为 0。
     */
    @Select("SELECT TO_CHAR(r.created_at, 'YYYY-MM-DD') AS date, " +
            "COALESCE(ROUND(AVG(r.rating), 1), 0) AS avgRating, " +
            "COUNT(*) AS reviewCount, " +
            "COALESCE(ROUND(AVG(r.taste_rating), 1), 0) AS tasteAvg, " +
            "COALESCE(ROUND(AVG(r.portion_rating), 1), 0) AS portionAvg, " +
            "COALESCE(ROUND(AVG(r.value_rating), 1), 0) AS valueAvg " +
            "FROM review r " +
            "WHERE r.dish_id = #{dishId} AND r.status = 'VISIBLE' AND r.created_at >= #{startDate} " +
            "GROUP BY TO_CHAR(r.created_at, 'YYYY-MM-DD') " +
            "ORDER BY TO_CHAR(r.created_at, 'YYYY-MM-DD') ASC")
    List<DishTrendDayVO> selectDailyTrend(@Param("dishId") Long dishId,
                                          @Param("startDate") LocalDateTime startDate);

}
