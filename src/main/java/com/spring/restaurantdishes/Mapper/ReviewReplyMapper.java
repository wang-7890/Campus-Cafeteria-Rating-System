package com.spring.restaurantdishes.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.spring.restaurantdishes.model.DataBase.ReviewReply;
import com.spring.restaurantdishes.model.VO.ReviewReplyItem;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface ReviewReplyMapper extends BaseMapper<ReviewReply> {
    @Select("SELECT r.id,r.review_id AS reviewId,r.content,u.nickname AS replierNickname," +
            "r.replier_role AS role,TO_CHAR(r.created_at, 'YYYY-MM-DD HH24:MI:SS') AS createdAt " +
            "FROM review_reply r JOIN \"user\" u ON u.id = r.replier_id " +
            "WHERE r.review_id = #{reviewId} " +
            "ORDER BY r.created_at ASC,r.id ASC")
    List<ReviewReplyItem> selectReplies(@Param("reviewId") Long reviewId);
}
