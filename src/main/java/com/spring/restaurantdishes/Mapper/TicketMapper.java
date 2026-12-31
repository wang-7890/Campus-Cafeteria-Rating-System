package com.spring.restaurantdishes.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.spring.restaurantdishes.model.DataBase.Ticket;
import com.spring.restaurantdishes.model.VO.TicketItem;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface TicketMapper extends BaseMapper<Ticket> {

    /**
     * 11.4 工单详情：基础字段 + dishName/windowName/creatorNickname/assigneeNickname。
     * assignee_id 可空，处理人用户表必须 LEFT JOIN；时间列直接映射 LocalDateTime。
     */
    @Select("SELECT t.id, t.ticket_no AS ticketNo, t.dish_id AS dishId, t.review_id AS reviewId, " +
            "t.category, t.title, t.description, t.status, " +
            "t.creator_id AS creatorId, t.window_id AS windowId, t.assignee_id AS assigneeId, " +
            "t.reply, t.version, t.created_at AS createdAt, t.updated_at AS updatedAt, t.finished_at AS finishedAt, " +
            "d.name AS dishName, cw.name AS windowName, cu.nickname AS creatorNickname, au.nickname AS assigneeNickname " +
            "FROM ticket t " +
            "JOIN dish d ON d.id = t.dish_id " +
            "JOIN canteen_window cw ON cw.id = t.window_id " +
            "JOIN \"user\" cu ON cu.id = t.creator_id " +
            "LEFT JOIN \"user\" au ON au.id = t.assignee_id " +
            "WHERE t.id = #{id}")
    TicketItem selectTicketDetail(@Param("id") Long id);
    @Update("UPDATE ticket SET status = 'ACCEPTED', reply = #{reply}, assignee_id = #{userId}, " +
            "version = version + 1 WHERE id = #{ticketId} AND status = 'PENDING' AND version = #{version}")
    int acceptTicket(@Param("ticketId") Long ticketId, @Param("version") Long version, @Param("reply") String reply, @Param("userId") Long userId);

    @Update("UPDATE ticket SET status = 'ACCEPTED', reply = #{reply}, " +
            "version = version + 1 WHERE id = #{ticketId} AND status = 'PENDING' AND version = #{version}")
    int adminAcceptTicket(@Param("ticketId") Long ticketId, @Param("version") Long version, @Param("reply") String reply);

    //11.6 更新处理进展：ACCEPTED→PROCESSING 或 PROCESSING→PROCESSING（PG 标准 SQL）
    @Update("UPDATE ticket SET status = 'PROCESSING', reply = #{reply}, assignee_id = #{assigneeId}, " +
            "version = version + 1 WHERE id = #{ticketId} AND status IN ('ACCEPTED', 'PROCESSING') AND version = #{version}")
    int progressTicket(@Param("ticketId") Long ticketId,
                       @Param("version") Long version,
                       @Param("reply") String reply,
                       @Param("assigneeId") Long assigneeId);

    //11.7 提交整改结果：仅 PROCESSING→PENDING_REVIEW（PG 标准 SQL）
    @Update("UPDATE ticket SET status = 'PENDING_REVIEW', reply = #{reply}, " +
            "version = version + 1 WHERE id = #{ticketId} AND status = 'PROCESSING' AND version = #{version}")
    int submitReviewTicket(@Param("ticketId") Long ticketId,
                           @Param("version") Long version,
                           @Param("reply") String reply);

    //11.8 复核通过：PENDING_REVIEW→COMPLETED 并写入完成时间（PG 标准 SQL）
    @Update("UPDATE ticket SET status = 'COMPLETED', finished_at = CURRENT_TIMESTAMP, " +
            "version = version + 1 WHERE id = #{ticketId} AND status = 'PENDING_REVIEW' AND version = #{version}")
    int passTicket(@Param("ticketId") Long ticketId, @Param("version") Long version);

    //11.8 复核退回：PENDING_REVIEW→PROCESSING 并清除完成时间
    @Update("UPDATE ticket SET status = 'PROCESSING', finished_at = NULL, " +
            "version = version + 1 WHERE id = #{ticketId} AND status = 'PENDING_REVIEW' AND version = #{version}")
    int returnTicket(@Param("ticketId") Long ticketId, @Param("version") Long version);

    //11.9 强制关闭：非终态→CLOSED，原因写入 reply 供创建人和窗口查看
    @Update("UPDATE ticket SET status = 'CLOSED', reply = #{reason}, " +
            "version = version + 1 WHERE id = #{ticketId} AND status NOT IN ('COMPLETED', 'CLOSED') AND version = #{version}")
    int closeTicket(@Param("ticketId") Long ticketId,
                    @Param("version") Long version,
                    @Param("reason") String reason);
}
