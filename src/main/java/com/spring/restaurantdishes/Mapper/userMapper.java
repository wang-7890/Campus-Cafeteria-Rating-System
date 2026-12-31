package com.spring.restaurantdishes.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.spring.restaurantdishes.model.DataBase.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface userMapper extends BaseMapper<User> {
    @Select("SELECT id FROM \"user\" WHERE role = 'ADMIN'")
    List<Long> adminIds();

    /** 锁定当前全部启用状态的管理员行（PG FOR UPDATE，14.3 防并发互禁最后管理员） */
    @Select("SELECT id FROM \"user\" WHERE role = 'ADMIN' AND status = 'ENABLED' FOR UPDATE")
    List<Long> lockEnabledAdminIds();
}
