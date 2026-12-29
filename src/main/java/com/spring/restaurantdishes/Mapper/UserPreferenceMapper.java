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
     * 用原生 UPSERT 绕开实体 @Id(KeyType.Auto) 在 insert 时忽略主键的问题。
     */
    @Insert("INSERT INTO user_preference (user_id, max_price, preferred_categories, excluded_categories, taste_tags) " +
            "VALUES (#{userId}, #{maxPrice}, #{preferredCategories}, #{excludedCategories}, #{tasteTags}) " +
            "ON DUPLICATE KEY UPDATE " +
            "max_price = VALUES(max_price), " +
            "preferred_categories = VALUES(preferred_categories), " +
            "excluded_categories = VALUES(excluded_categories), " +
            "taste_tags = VALUES(taste_tags)")
    int upsert(@Param("userId") Long userId,
               @Param("maxPrice") BigDecimal maxPrice,
               @Param("preferredCategories") String preferredCategories,
               @Param("excludedCategories") String excludedCategories,
               @Param("tasteTags") String tasteTags);
}
