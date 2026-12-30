package com.spring.restaurantdishes.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.spring.restaurantdishes.model.DataBase.WindowStaff;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface WindowStaffMapper extends BaseMapper<WindowStaff> {

    @Select("SELECT window_id FROM window_staff WHERE user_id =#{userId}")
    List<Long> windowsIds(@Param("userId")Long userId);
}
