package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.DTO.AdminAddDish;
import com.spring.restaurantdishes.model.DTO.AdminGetDishes;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.DataBase.Dish;
import com.spring.restaurantdishes.service.AdminService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class AdminController {

    @Autowired
    private AdminService adminService;

    @GetMapping("/admin/dishes")
    public Result<PageBean<Dish>> adminGetDishes(@ModelAttribute @Validated AdminGetDishes adminGetDishes) {
        requireAdmin();
        return adminService.getDishesDetail(adminGetDishes);
    }

    @PostMapping("/admin/dishes")
    public Result<Map<String, Long>> addNewDish(@RequestBody @Validated AdminAddDish newDish) {
        requireAdmin();
        return adminService.addNew(newDish);
    }

    @PutMapping("/admin/dishes/{id}")
    public Result<Void> adminUpdateDish(@PathVariable("id") Long id, @RequestBody @Validated AdminAddDish newDish) {
        requireAdmin();
        return adminService.updateDish(id, newDish);
    }

    @DeleteMapping("/admin/dishes/{id}")
    public Result<Void> adminDeleteDish(@PathVariable("id") Long id) {
        requireAdmin();
        return adminService.deleteDish(id);
    }

    // 每个请求现场取角色：Controller 是单例，成员变量缓存 ThreadLocal 会串用户
    private void requireAdmin() {
        Map<String, Object> claims = threadLocalUtils.get();
        if (claims == null || !"ADMIN".equals(claims.get("role"))) {
            throw new BizException("无管理员权限", 403);
        }
    }
}
