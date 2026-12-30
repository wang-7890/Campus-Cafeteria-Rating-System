package com.spring.restaurantdishes.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.spring.restaurantdishes.model.DataBase.DishSupply;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface DishSupplyMapper extends BaseMapper<DishSupply> {


    @Select("SELECT dish_id FROM dish_supply " +
            "WHERE supply_date = CURRENT_DATE AND meal_period IN ('ALL_DAY', #{mealPeriod}) " +
            "AND supply_status = 'SOLD_OUT'")
    List<Long> selectSoldOutDishIds(@Param("mealPeriod") String mealPeriod);

    @Update("UPDATE dish_supply SET supply_status = #{supplyStatus}, version = version + 1 " +
            "WHERE id = #{id} AND version = #{version}")
    int updateSupplyWithVersion(@Param("id") Long id,
                                @Param("version") Integer version,
                                @Param("supplyStatus") String supplyStatus);
}
