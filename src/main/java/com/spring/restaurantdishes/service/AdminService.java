package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.DTO.AdminAddDish;
import com.spring.restaurantdishes.model.DTO.AdminGetDishes;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.DataBase.Dish;

import java.util.Map;

public interface AdminService {
    //分页查询所有菜品
    Result<PageBean<Dish>> getDishesDetail(AdminGetDishes adminGetDishes);
    //新增菜品
    Result<Map<String, Long>> addNew(AdminAddDish newDish);
    //修改菜品
    Result<Void> updateDish(Long id, AdminAddDish newDish);
    //下架菜品
    Result<Void> deleteDish(Long id);
}
