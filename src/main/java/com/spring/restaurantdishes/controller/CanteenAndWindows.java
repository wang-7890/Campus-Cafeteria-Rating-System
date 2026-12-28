package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.AddNewCanteenDTO;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.vo.CanteensVo;
import com.spring.restaurantdishes.model.vo.WindowsVo;
import com.spring.restaurantdishes.service.CanteenAndWindowsService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController("/api")
public class CanteenAndWindows {
    @Autowired
    private CanteenAndWindowsService canteenAndWindowsService;

    @GetMapping("/canteen")
    public Result<List<CanteensVo>> canteensList() {
        return canteenAndWindowsService.getCanteens();
    }

    @GetMapping("/canteens/{id}/windows")
    public Result<List<WindowsVo>> windowsList(@PathVariable("id") Long canteenId){
        return canteenAndWindowsService.getWindows(canteenId);
    }

    @PostMapping("/admin/canteens")
    public Result<Map<String,Long>> addNewCanteen(@RequestBody AddNewCanteenDTO newCanteen){
        Map<String, Object> claims = threadLocalUtils.get();
        if (!"ADMIN".equals(claims.get("role"))){
            throw new BizException("没有足够的权限",404);
        }
        return canteenAndWindowsService.addNewCanteen(newCanteen);
    }
}
