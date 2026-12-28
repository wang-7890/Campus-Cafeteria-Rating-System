package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.model.DTO.AddNewCanteenDTO;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.vo.CanteensVo;
import com.spring.restaurantdishes.model.vo.WindowsVo;

import java.util.List;
import java.util.Map;

public interface CanteenAndWindowsService {
    Result<List<CanteensVo>> getCanteens();

    Result<List<WindowsVo>> getWindows(Long canteenId);

    Result<Map<String, Long>> addNewCanteen(AddNewCanteenDTO newCanteen);
}
