package com.spring.restaurantdishes.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.spring.restaurantdishes.model.DataBase.UserPreference;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;

@Mapper
public interface UserPreferenceMapper extends BaseMapper<UserPreference> {

    /**
     * 全量保存用户偏好（一人一条）：存在则覆盖更新，不存在则插入。
     * user_id 是手动分配的用户主键，通过 PostgreSQL UPSERT 保证一人一条。
     */
    @Insert("INSERT INTO user_preference (user_id, max_price, preferred_categories, excluded_categories, taste_tags) " +
            "VALUES (#{userId}, #{maxPrice}, CAST(#{preferredCategories} AS JSONB), " +
            "CAST(#{excludedCategories} AS JSONB), CAST(#{tasteTags} AS JSONB)) " +
            "ON CONFLICT (user_id) DO UPDATE SET " +
            "max_price = EXCLUDED.max_price, " +
            "preferred_categories = EXCLUDED.preferred_categories, " +
            "excluded_categories = EXCLUDED.excluded_categories, " +
            "taste_tags = EXCLUDED.taste_tags")
    int upsert(@Param("userId") Long userId,
               @Param("maxPrice") BigDecimal maxPrice,
               @Param("preferredCategories") String preferredCategories,
               @Param("excludedCategories") String excludedCategories,
               @Param("tasteTags") String tasteTags);
}
