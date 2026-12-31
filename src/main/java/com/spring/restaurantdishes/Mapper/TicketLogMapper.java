package com.spring.restaurantdishes.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.spring.restaurantdishes.model.DataBase.TicketLog;
import com.spring.restaurantdishes.model.VO.TicketLogItem;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface TicketLogMapper extends BaseMapper<TicketLog> {

    /**
     * 11.10 工单状态日志（PG 标准 SQL：TO_CHAR 格式化时间，双引号 user 表名）
     */
    @Select("SELECT tl.id, tl.from_status AS fromStatus, tl.to_status AS toStatus, " +
            "COALESCE(u.nickname, '') AS operatorNickname, tl.operator_role AS operatorRole, " +
            "tl.comment, TO_CHAR(tl.created_at, 'YYYY-MM-DD HH24:MI:SS') AS createdAt " +
            "FROM ticket_log tl " +
            "LEFT JOIN \"user\" u ON u.id = tl.operator_id " +
            "WHERE tl.ticket_id = #{ticketId} " +
            "ORDER BY tl.created_at ASC, tl.id ASC")
    List<TicketLogItem> selectTicketLogs(@Param("ticketId") Long ticketId);
}
