package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.*;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.CanteensVo;
import com.spring.restaurantdishes.model.VO.DishListItem;
import com.spring.restaurantdishes.model.VO.WindowsVo;
import com.spring.restaurantdishes.service.CanteenAndWindowsService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CanteenAndWindows {
    @Autowired
    private CanteenAndWindowsService canteenAndWindowsService;

    //9.1 查询食堂列表（公开）
    @GetMapping("/canteens")
    public Result<List<CanteensVo>> canteensList() {
        return canteenAndWindowsService.getCanteens();
    }

    //9.2 查询食堂窗口（公开）
    @GetMapping("/canteens/{id}/windows")
    public Result<List<WindowsVo>> windowsList(@PathVariable("id") Long canteenId) {
        return canteenAndWindowsService.getWindows(canteenId);
    }

    //9.3 新增食堂
    @PostMapping("/admin/canteens")
    public Result<Map<String, Long>> addNewCanteen(@RequestBody @Validated AddNewCanteenDTO newCanteen) {
        requireAdmin();
        return canteenAndWindowsService.addNewCanteen(newCanteen);
    }

    //9.4 修改食堂
    @PutMapping("/admin/canteens/{id}")
    public Result<Void> updateCanteen(@PathVariable("id") Long id,
                                      @RequestBody @Validated UpdateCanteenDTO request) {
        requireAdmin();
        return canteenAndWindowsService.updateCanteen(id, request);
    }

    //9.5新增窗口
    @PostMapping("/admin/windows")
    public Result<Map<String,Long>> addNewWindow(@Validated @RequestBody AddNewWindowDTO newWindow){
        requireAdmin();
        return canteenAndWindowsService.addNewWindows(newWindow);
    }

    //9.6修改窗口（全量更新授权）
    @PutMapping("/admin/windows/{id}")
    public Result<Void> updateWindows(@PathVariable("id") Long id,
                                      @Validated @RequestBody UpdateWindowDTO request) {
        requireAdmin();
        Map<String, Object> claims = threadLocalUtils.get();
        Long adminId = (Long) claims.get("userId");
        return canteenAndWindowsService.updateWindows(id, request, adminId);
    }

    //9.7 食堂端查询本窗口菜品（含已上架和已下架）
    @GetMapping("/canteen/dishes")
    public Result<PageBean<DishListItem>> canteenDishes(@Validated @ModelAttribute CanteenDishesQuery request) {
        Map<String, Object> claims = threadLocalUtils.get();
        if (claims == null || !"CANTEEN".equals(claims.get("role"))) {
            throw new BizException("仅食堂工作人员可访问", 403);
        }
        Long staffId = (Long) claims.get("userId");
        return canteenAndWindowsService.getCanteenDishes(staffId, request);
    }

    //9.8修改菜品供应状态
    @GetMapping("/canteen/dishes/{id}/supply")
    public Result<Void> updateDishSupply(@PathVariable("id") Long dishId,@Validated @RequestBody UpdateDishSupplyDTO request ){
        Map<String, Object> claims = threadLocalUtils.get();
        if (claims == null || !"CANTEEN".equals(claims.get("role"))) {
            throw new BizException("无权限", 403);
        }
        Long userId = (Long) claims.get("userId");
        return canteenAndWindowsService.updateDishSupplyStatus(dishId,request,userId);
    }
    private void requireAdmin() {
        Map<String, Object> claims = threadLocalUtils.get();
        if (claims == null || !"ADMIN".equals(claims.get("role"))) {
            throw new BizException("无管理员权限", 403);
        }
    }
}
