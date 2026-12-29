package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.FavoritePageDTO;
import com.spring.restaurantdishes.model.DTO.SavePreferenceDTO;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.FavoriteDishVO;
import com.spring.restaurantdishes.model.VO.PreferenceVo;
import com.spring.restaurantdishes.service.FavoritesService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class FavoritesController {
    @Autowired
    private FavoritesService favoritesService;

    @PostMapping("/users/me/favorites/{dishId}")
    public Result<Void> addFavorites(@PathVariable("dishId")Long dishId){
        isUser();
        Map<String,Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        return favoritesService.addFavorite(dishId,userId);

    }

    @DeleteMapping("/users/me/favorites/{dishId}")
    public Result<Void> removeFavorites(@PathVariable("dishId") Long dishId) {
        isUser();
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        return favoritesService.removeFavorite(dishId, userId);
    }

    @GetMapping("/users/me/favorites")
    public Result<PageBean<FavoriteDishVO>> myFavorites(@Validated @ModelAttribute FavoritePageDTO request) {
        isUser();
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        return favoritesService.getFavoriteDish(userId,request);
    }

    //10.4 查询我的饮食偏好
    @GetMapping("/users/me/preferences")
    public Result<PreferenceVo> getPreference() {
        isUser();
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        return favoritesService.getPreference(userId);
    }

    //10.5 保存我的饮食偏好（全量）
    @PutMapping("/users/me/preferences")
    public Result<Void> savePreference(@Validated @RequestBody SavePreferenceDTO request) {
        isUser();
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        return favoritesService.savePreference(userId, request);
    }

    private void isUser(){
        Map<String, Object> claims = threadLocalUtils.get();
        if (claims == null || !"USER".equals(claims.get("role"))) {
            throw new BizException("无权限", 403);
        }
    }
}
