package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.model.DTO.*;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.CanteensVo;
import com.spring.restaurantdishes.model.VO.DishListItem;
import com.spring.restaurantdishes.model.VO.WindowsVo;

import java.util.List;
import java.util.Map;

public interface CanteenAndWindowsService {
    Result<List<CanteensVo>> getCanteens();

    Result<List<WindowsVo>> getWindows(Long canteenId);

    Result<Map<String, Long>> addNewCanteen(AddNewCanteenDTO newCanteen);

    Result<Void> updateCanteen(Long id, UpdateCanteenDTO request);

    Result<Map<String, Long>> addNewWindows(AddNewWindowDTO newWindow);

    Result<Void> updateWindows(Long id, UpdateWindowDTO request, Long adminId);

    Result<PageBean<DishListItem>> getCanteenDishes(Long staffId, CanteenDishesQuery request);

    Result<Void> updateDishSupplyStatus(Long dishId, UpdateDishSupplyDTO request, Long userId);
}
