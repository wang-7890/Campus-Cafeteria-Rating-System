package com.spring.restaurantdishes.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.spring.restaurantdishes.model.DataBase.ReviewTag;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
@Mapper
public interface ReviewTagMapper extends BaseMapper<ReviewTag> {

    @Select("SELECT tag FROM review_tag WHERE review_id = #{reviewId}")
    List<String> selectTagsByReviewId(@Param("reviewId") Long reviewId);

    /**
     * 菜品的高频评价标签（接口文档 2.5.1，最多 5 个）：
     * 聚合该菜全部 VISIBLE 评价的标签，按频次倒序取前 5。
     */
    @Select("SELECT t.tag FROM review_tag t JOIN Review r ON r.id = t.review_id " +
            "WHERE r.dish_id = #{dishId} AND r.status = 'VISIBLE' " +
            "GROUP BY t.tag ORDER BY COUNT(*) DESC LIMIT 5")
    List<String> selectCommonTags(@Param("dishId") Long dishId);


    @Select("SELECT t.tag FROM review_tag t " +
            "WHERE t.review_id = #{reviewId}" +
            "GROUP BY t.tag ORDER BY COUNT(*) DESC LIMIT 5")
    List<String> selectReviewTags(@Param("reviewId") Long reviewId);
}
