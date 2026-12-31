package com.spring.restaurantdishes.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.spring.restaurantdishes.model.DataBase.Favorite;
import com.spring.restaurantdishes.model.VO.FavoriteDishVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface FavoriteMapper extends BaseMapper<Favorite> {
    @Select("SELECT d.id, d.name, d.canteen_name AS canteenName, d.window_name AS windowName, " +
            "d.category, d.price, d.image_url AS imageUrl, d.avg_rating AS avgRating, " +
            "d.review_count AS reviewCount, " +
            "TO_CHAR(f.created_at, 'YYYY-MM-DD HH24:MI:SS') AS favoritedAt, d.status " +
            "FROM favorite f JOIN dish d ON d.id = f.dish_id " +
            "WHERE f.user_id = #{userId} " +
            "ORDER BY f.created_at DESC, f.id DESC " +          // 按收藏时间倒序，收藏 ID 兜底
            "LIMIT #{size} OFFSET #{offset}")
    List<FavoriteDishVO> pageUserFavorites(@Param("userId") Long userId,
                                           @Param("offset") int offset,
                                           @Param("size") int size);

    @Select("SELECT COUNT(*) FROM favorite WHERE user_id = #{userId}")
    long countUserFavorites(@Param("userId") Long userId);

    @org.apache.ibatis.annotations.Insert("INSERT INTO favorite (user_id, dish_id) " +
            "VALUES (#{userId}, #{dishId}) ON CONFLICT (user_id, dish_id) DO NOTHING")
    int insertIgnore(@Param("userId") Long userId, @Param("dishId") Long dishId);

}
