package com.spring.restaurantdishes.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.spring.restaurantdishes.model.vo.AdminReviewItem;
import com.spring.restaurantdishes.model.vo.DishExtensionInfo;
import com.spring.restaurantdishes.model.vo.MyReviewItem;
import com.spring.restaurantdishes.model.vo.ReviewItem;
import com.spring.restaurantdishes.model.DataBase.review;

import dev.langchain4j.agent.tool.P;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
@Mapper
public interface ReviewMapper extends BaseMapper<review> {

    /**
     * 公开评价总数（接口文档 4.4）：只统计 VISIBLE；tag 非空时只统计带该标签的评价
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM review r " +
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
            "FROM review r JOIN \"user\" u ON u.id = r.user_id " +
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

    @Update("UPDATE review SET rating = #{rating}, content = #{content}, " +
            "taste_rating = #{tasteRating}, portion_rating = #{portionRating}, value_rating = #{valueRating} " +
            "WHERE id = #{reviewId}")
    int updateReview(@Param("reviewId") Long reviewId,
                     @Param("rating") Integer rating,
                     @Param("content") String content,
                     @Param("tasteRating") Integer tasteRating,
                     @Param("portionRating") Integer portionRating,
                     @Param("valueRating") Integer valueRating);
    @Select("SELECT COUNT(*) FROM review WHERE user_id = #{userId}")
    long countByUserId(@Param("userId") Long userId);

    @Select("SELECT r.id, r.dish_id AS dishId, r.user_id AS userId, usr.nickname, " +
            "d.name AS dishName, d.canteen_name AS canteenName, r.rating, r.content, " +
            "TO_CHAR(r.created_at, 'YYYY-MM-DD HH24:MI:SS') AS createdAt, " +
            "TO_CHAR(r.updated_at, 'YYYY-MM-DD HH24:MI:SS') AS updatedAt " +
            "FROM review r " +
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
            "FROM review WHERE dish_id = #{dishId} AND status = 'VISIBLE'")
    Map<String,BigDecimal> calculateAvg(@Param("dishId") Long dishId);

    /**
     * 8.4 管理员分页查询评价的总数与列表：reportStatus 筛选"具有相应状态举报"的评价（EXISTS）；
     * 日期用范围条件（endDate 含当天），保持 created_at 索引可用。
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM review r JOIN dish d ON d.id = r.dish_id " +
            "WHERE 1=1 " +
            "<if test='keyword != null'>AND (r.content LIKE CONCAT('%', #{keyword}, '%') OR d.name LIKE CONCAT('%', #{keyword}, '%'))</if> " +
            "<if test='status != null'>AND r.status = #{status}</if> " +
            "<if test='reportStatus != null'>AND EXISTS (SELECT 1 FROM review_report rp WHERE rp.review_id = r.id AND rp.status = #{reportStatus})</if> " +
            "<if test='canteenId != null'>AND d.canteen_id = #{canteenId}</if> " +
            "<if test='windowId != null'>AND d.window_id = #{windowId}</if> " +
            "<if test='startDate != null'>AND r.created_at &gt;= #{startDate}</if> " +
            "<if test='endDate != null'>AND r.created_at &lt; DATE_ADD(#{endDate}, INTERVAL 1 DAY)</if> " +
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
            "DATE_FORMAT(r.created_at, '%Y-%m-%d %H:%i:%s') AS createdAt, " +
            "(SELECT COUNT(*) FROM review_report rp WHERE rp.review_id = r.id) AS reportCount, " +
            "(SELECT COUNT(*) FROM review_report rp WHERE rp.review_id = r.id AND rp.status = 'PENDING') AS pendingReportCount " +
            "FROM review r JOIN dish d ON d.id = r.dish_id JOIN `user` u ON u.id = r.user_id " +
            "WHERE 1=1 " +
            "<if test='keyword != null'>AND (r.content LIKE CONCAT('%', #{keyword}, '%') OR d.name LIKE CONCAT('%', #{keyword}, '%'))</if> " +
            "<if test='status != null'>AND r.status = #{status}</if> " +
            "<if test='reportStatus != null'>AND EXISTS (SELECT 1 FROM review_report rp WHERE rp.review_id = r.id AND rp.status = #{reportStatus})</if> " +
            "<if test='canteenId != null'>AND d.canteen_id = #{canteenId}</if> " +
            "<if test='windowId != null'>AND d.window_id = #{windowId}</if> " +
            "<if test='startDate != null'>AND r.created_at &gt;= #{startDate}</if> " +
            "<if test='endDate != null'>AND r.created_at &lt; DATE_ADD(#{endDate}, INTERVAL 1 DAY)</if> " +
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

}
