package com.spring.restaurantdishes.Mapper;

import com.spring.restaurantdishes.model.VO.CanteenOverviewVO;
import com.spring.restaurantdishes.model.VO.CanteenStatItemVO;
import com.spring.restaurantdishes.model.VO.NameCountVO;
import com.spring.restaurantdishes.model.VO.WindowTicketStatVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 统计分析 SQL（全部为 PostgreSQL 标准方言）
 */
@Mapper
public interface StatsMapper {

    // ================= 13.2 食堂公开概览 =================

    @Select("SELECT COUNT(*) FROM dish WHERE canteen_id = #{canteenId} AND status = 1")
    long countOnSaleDishesByCanteen(@Param("canteenId") Long canteenId);

    @Select("SELECT COUNT(r.id) AS reviewCount, COALESCE(ROUND(AVG(r.rating), 1), 0) AS avgRating " +
            "FROM review r JOIN dish d ON d.id = r.dish_id " +
            "WHERE d.canteen_id = #{canteenId} AND r.status = 'VISIBLE'")
    CanteenOverviewVO selectCanteenReviewSummary(@Param("canteenId") Long canteenId);

    @Select("SELECT COUNT(*) FROM ticket t JOIN canteen_window cw ON cw.id = t.window_id " +
            "WHERE cw.canteen_id = #{canteenId} AND t.status = 'COMPLETED'")
    long countCompletedTicketsByCanteen(@Param("canteenId") Long canteenId);

    @Select("SELECT t.tag FROM review_tag t " +
            "JOIN review r ON r.id = t.review_id " +
            "JOIN dish d ON d.id = r.dish_id " +
            "WHERE r.status = 'VISIBLE' AND d.canteen_id = #{canteenId} " +
            "GROUP BY t.tag ORDER BY COUNT(*) DESC, t.tag ASC LIMIT 10")
    List<String> selectCanteenCommonTags(@Param("canteenId") Long canteenId);

    // ================= 13.3 食堂端工单统计 =================

    @Select("<script>" +
            "SELECT t.status AS name, COUNT(*) AS count FROM ticket t " +
            "WHERE t.window_id IN <foreach collection='windowIds' item='w' open='(' separator=',' close=')'>#{w}</foreach> " +
            "AND t.created_at &gt;= #{startTime} AND t.created_at &lt; #{endTime} " +
            "GROUP BY t.status ORDER BY t.status" +
            "</script>")
    List<NameCountVO> selectTicketStatusCounts(@Param("windowIds") List<Long> windowIds,
                                               @Param("startTime") LocalDateTime startTime,
                                               @Param("endTime") LocalDateTime endTime);

    @Select("<script>" +
            "SELECT t.category AS name, COUNT(*) AS count FROM ticket t " +
            "WHERE t.window_id IN <foreach collection='windowIds' item='w' open='(' separator=',' close=')'>#{w}</foreach> " +
            "AND t.created_at &gt;= #{startTime} AND t.created_at &lt; #{endTime} " +
            "GROUP BY t.category ORDER BY t.category" +
            "</script>")
    List<NameCountVO> selectTicketCategoryCounts(@Param("windowIds") List<Long> windowIds,
                                                 @Param("startTime") LocalDateTime startTime,
                                                 @Param("endTime") LocalDateTime endTime);

    /** 平均受理时长（分钟）：创建到首次 ACCEPTED 日志时间差的均值 */
    @Select("<script>" +
            "SELECT COALESCE(ROUND(AVG(EXTRACT(EPOCH FROM (s.accept_time - t.created_at)) / 60.0), 1), 0) " +
            "FROM ticket t JOIN (" +
            "  SELECT ticket_id, MIN(created_at) AS accept_time FROM ticket_log " +
            "  WHERE to_status = 'ACCEPTED' GROUP BY ticket_id" +
            ") s ON s.ticket_id = t.id " +
            "WHERE t.window_id IN <foreach collection='windowIds' item='w' open='(' separator=',' close=')'>#{w}</foreach> " +
            "AND t.created_at &gt;= #{startTime} AND t.created_at &lt; #{endTime}" +
            "</script>")
    BigDecimal selectAvgAcceptMinutes(@Param("windowIds") List<Long> windowIds,
                                      @Param("startTime") LocalDateTime startTime,
                                      @Param("endTime") LocalDateTime endTime);

    /** 平均完成时长（分钟）：创建到首次 COMPLETED 日志时间差的均值 */
    @Select("<script>" +
            "SELECT COALESCE(ROUND(AVG(EXTRACT(EPOCH FROM (s.complete_time - t.created_at)) / 60.0), 1), 0) " +
            "FROM ticket t JOIN (" +
            "  SELECT ticket_id, MIN(created_at) AS complete_time FROM ticket_log " +
            "  WHERE to_status = 'COMPLETED' GROUP BY ticket_id" +
            ") s ON s.ticket_id = t.id " +
            "WHERE t.window_id IN <foreach collection='windowIds' item='w' open='(' separator=',' close=')'>#{w}</foreach> " +
            "AND t.created_at &gt;= #{startTime} AND t.created_at &lt; #{endTime}" +
            "</script>")
    BigDecimal selectAvgCompleteMinutes(@Param("windowIds") List<Long> windowIds,
                                        @Param("startTime") LocalDateTime startTime,
                                        @Param("endTime") LocalDateTime endTime);

    /** 复核退回次数：PENDING_REVIEW -> PROCESSING 的日志条数（按日志发生时间过滤） */
    @Select("<script>" +
            "SELECT COUNT(*) FROM ticket_log tl JOIN ticket t ON t.id = tl.ticket_id " +
            "WHERE t.window_id IN <foreach collection='windowIds' item='w' open='(' separator=',' close=')'>#{w}</foreach> " +
            "AND tl.from_status = 'PENDING_REVIEW' AND tl.to_status = 'PROCESSING' " +
            "AND tl.created_at &gt;= #{startTime} AND tl.created_at &lt; #{endTime}" +
            "</script>")
    long countReturnLogsByWindow(@Param("windowIds") List<Long> windowIds,
                                 @Param("startTime") LocalDateTime startTime,
                                 @Param("endTime") LocalDateTime endTime);

    @Select("<script>" +
            "SELECT cw.id AS windowId, cw.name AS windowName, " +
            "COUNT(t.id) AS ticketCount, " +
            "COALESCE(SUM(CASE WHEN t.status = 'COMPLETED' THEN 1 ELSE 0 END), 0) AS completedCount " +
            "FROM canteen_window cw LEFT JOIN ticket t ON t.window_id = cw.id " +
            "  AND t.created_at &gt;= #{startTime} AND t.created_at &lt; #{endTime} " +
            "WHERE cw.id IN <foreach collection='windowIds' item='w' open='(' separator=',' close=')'>#{w}</foreach> " +
            "GROUP BY cw.id, cw.name ORDER BY cw.id" +
            "</script>")
    List<WindowTicketStatVO> selectWindowTicketStats(@Param("windowIds") List<Long> windowIds,
                                                     @Param("startTime") LocalDateTime startTime,
                                                     @Param("endTime") LocalDateTime endTime);

    // ================= 13.4 管理员全局统计 =================

    @Select("SELECT COUNT(*) FROM \"user\" WHERE status = #{status}")
    long countUsersByStatus(@Param("status") String status);

    @Select("SELECT COUNT(*) FROM dish WHERE status = #{status}")
    long countDishesByStatus(@Param("status") Integer status);

    @Select("SELECT COUNT(DISTINCT dish_id) FROM dish_supply WHERE supply_date = CURRENT_DATE AND supply_status = 'SOLD_OUT'")
    long countTodaySoldOutDishes();

    @Select("<script>" +
            "SELECT COUNT(*) FROM review r JOIN dish d ON d.id = r.dish_id WHERE r.status = 'VISIBLE' " +
            "<if test='canteenId != null'>AND (d.canteen_id = #{canteenId} OR (d.canteen_id IS NULL AND d.canteen_name = (SELECT name FROM canteen WHERE id = #{canteenId})))</if> " +
            "<if test='startTime != null'>AND r.created_at &gt;= #{startTime}</if> " +
            "<if test='endTime != null'>AND r.created_at &lt; #{endTime}</if>" +
            "</script>")
    long countVisibleReviews(@Param("canteenId") Long canteenId,
                             @Param("startTime") LocalDateTime startTime,
                             @Param("endTime") LocalDateTime endTime);

    @Select("SELECT COUNT(*) FROM review WHERE status = 'HIDDEN'")
    long countHiddenReviews();

    @Select("SELECT COUNT(*) FROM review_report WHERE status = 'PENDING'")
    long countPendingReports();

    @Select("<script>" +
            "SELECT t.status AS name, COUNT(*) AS count FROM ticket t WHERE 1=1 " +
            "<if test='canteenId != null'>AND t.window_id IN (SELECT id FROM canteen_window WHERE canteen_id = #{canteenId})</if> " +
            "<if test='startTime != null'>AND t.created_at &gt;= #{startTime}</if> " +
            "<if test='endTime != null'>AND t.created_at &lt; #{endTime}</if> " +
            "GROUP BY t.status ORDER BY t.status" +
            "</script>")
    List<NameCountVO> selectGlobalTicketStatusCounts(@Param("canteenId") Long canteenId,
                                                     @Param("startTime") LocalDateTime startTime,
                                                     @Param("endTime") LocalDateTime endTime);

    @Select("<script>" +
            "SELECT COALESCE(ROUND(AVG(EXTRACT(EPOCH FROM (s.complete_time - t.created_at)) / 60.0), 1), 0) " +
            "FROM ticket t JOIN (" +
            "  SELECT ticket_id, MIN(created_at) AS complete_time FROM ticket_log " +
            "  WHERE to_status = 'COMPLETED' GROUP BY ticket_id" +
            ") s ON s.ticket_id = t.id WHERE 1=1 " +
            "<if test='canteenId != null'>AND t.window_id IN (SELECT id FROM canteen_window WHERE canteen_id = #{canteenId})</if> " +
            "<if test='startTime != null'>AND t.created_at &gt;= #{startTime}</if> " +
            "<if test='endTime != null'>AND t.created_at &lt; #{endTime}</if>" +
            "</script>")
    BigDecimal selectGlobalAvgCompleteMinutes(@Param("canteenId") Long canteenId,
                                              @Param("startTime") LocalDateTime startTime,
                                              @Param("endTime") LocalDateTime endTime);

    /** 复核结果总次数（从 PENDING_REVIEW 离开进入 COMPLETED 或 PROCESSING 的日志数，按日志时间过滤） */
    @Select("<script>" +
            "SELECT COUNT(*) FROM ticket_log tl JOIN ticket t ON t.id = tl.ticket_id WHERE tl.from_status = 'PENDING_REVIEW' " +
            "<if test='canteenId != null'>AND t.window_id IN (SELECT id FROM canteen_window WHERE canteen_id = #{canteenId})</if> " +
            "<if test='startTime != null'>AND tl.created_at &gt;= #{startTime}</if> " +
            "<if test='endTime != null'>AND tl.created_at &lt; #{endTime}</if>" +
            "</script>")
    long countReviewResults(@Param("canteenId") Long canteenId,
                            @Param("startTime") LocalDateTime startTime,
                            @Param("endTime") LocalDateTime endTime);

    /** 复核退回次数（from PENDING_REVIEW to PROCESSING 的日志数） */
    @Select("<script>" +
            "SELECT COUNT(*) FROM ticket_log tl JOIN ticket t ON t.id = tl.ticket_id " +
            "WHERE tl.from_status = 'PENDING_REVIEW' AND tl.to_status = 'PROCESSING' " +
            "<if test='canteenId != null'>AND t.window_id IN (SELECT id FROM canteen_window WHERE canteen_id = #{canteenId})</if> " +
            "<if test='startTime != null'>AND tl.created_at &gt;= #{startTime}</if> " +
            "<if test='endTime != null'>AND tl.created_at &lt; #{endTime}</if>" +
            "</script>")
    long countReviewReturns(@Param("canteenId") Long canteenId,
                            @Param("startTime") LocalDateTime startTime,
                            @Param("endTime") LocalDateTime endTime);

    /** 各食堂统计：关联子查询分别算评价量、工单量、完成量，避免多表 JOIN 叉乘 */
    @Select("<script>" +
            "SELECT c.id AS canteenId, c.name AS canteenName, " +
            "  (SELECT COUNT(*) FROM review r JOIN dish d ON d.id = r.dish_id " +
            "    WHERE r.status = 'VISIBLE' AND (d.canteen_id = c.id OR (d.canteen_id IS NULL AND d.canteen_name = c.name)) " +
            "    <if test='startTime != null'>AND r.created_at &gt;= #{startTime}</if> " +
            "    <if test='endTime != null'>AND r.created_at &lt; #{endTime}</if>) AS reviewCount, " +
            "  (SELECT COUNT(*) FROM ticket t WHERE t.window_id IN (SELECT id FROM canteen_window WHERE canteen_id = c.id) " +
            "    <if test='startTime != null'>AND t.created_at &gt;= #{startTime}</if> " +
            "    <if test='endTime != null'>AND t.created_at &lt; #{endTime}</if>) AS ticketCount, " +
            "  (SELECT COUNT(*) FROM ticket t WHERE t.status = 'COMPLETED' AND t.window_id IN (SELECT id FROM canteen_window WHERE canteen_id = c.id) " +
            "    <if test='startTime != null'>AND t.created_at &gt;= #{startTime}</if> " +
            "    <if test='endTime != null'>AND t.created_at &lt; #{endTime}</if>) AS completedCount " +
            "FROM canteen c " +
            "<if test='canteenId != null'>WHERE c.id = #{canteenId}</if> " +
            "ORDER BY c.id" +
            "</script>")
    List<CanteenStatItemVO> selectCanteenStatItems(@Param("canteenId") Long canteenId,
                                                  @Param("startTime") LocalDateTime startTime,
                                                  @Param("endTime") LocalDateTime endTime);
}
