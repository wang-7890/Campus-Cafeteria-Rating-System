package com.spring.restaurantdishes.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.spring.restaurantdishes.model.DataBase.user;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface userMapper extends BaseMapper<user> {
    @Select("SELECT id FROM user WHERE role='ADMIN'")
    List<Long> adminIds();
}
