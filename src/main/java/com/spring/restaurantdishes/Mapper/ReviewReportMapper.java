package com.spring.restaurantdishes.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.spring.restaurantdishes.model.DataBase.ReviewReport;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface ReviewReportMapper extends BaseMapper<ReviewReport> {

    /**
     * 同一用户对同一评价的待处理举报数（接口文档 8.1：存在待处理举报时重复提交返回 409）。
     */
    @Select("SELECT COUNT(*) FROM review_report " +
            "WHERE review_id = #{reviewId} AND reporter_id = #{reporterId} AND status = 'PENDING'")
    int count(@Param("reviewId") Long reviewId, @Param("reporterId") Long reporterId);
}
