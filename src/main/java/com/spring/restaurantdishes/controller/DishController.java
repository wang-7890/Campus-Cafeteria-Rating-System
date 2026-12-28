package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.*;
import com.spring.restaurantdishes.model.vo.*;
import com.spring.restaurantdishes.model.DTO.DishDetailPage;
import com.spring.restaurantdishes.model.DTO.DishPage;
import com.spring.restaurantdishes.service.DishService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class DishController {
    @Autowired
    private DishService dishService;

    public DishController(DishService dishService) {
        this.dishService = dishService;
    }

    @GetMapping("/dishes")
    public Result<PageBean<DishListItem>> dishes(@Validated @ModelAttribute DishPage dishPage) {
        return Result.success(dishService.pageDishes(dishPage));
    }

    @GetMapping("/dishes/hot")
    public Result<List<DishListItem>> hotDishes(@RequestParam(defaultValue = "10") Integer limit) {
        if (limit < 1 || limit > 20) {
            throw new BizException("limit: 返回数量必须在1～20之间", 400);
        }
        return Result.success(dishService.Hotdishes(limit));
    }

    @GetMapping("/dishes/{id}")
    public Result<DishDetail> dishesDetails(@PathVariable("id") Long id) {
        return dishService.DishDetail(id);
    }

    @GetMapping("/dishes/{id}/extension")
    public Result<DishExtensionInfo> extraDishInfo(@PathVariable("id") Long dishId) {
        return dishService.extraDishInfo(dishId);
    }

    @GetMapping("/dishes/{id}/reviews")
    public Result<PageBean<ReviewItem>> dishReviews(@PathVariable("id") Long id,
                                                    @Validated @ModelAttribute DishDetailPage dishDetailPage) {
        return dishService.getDishReviews(dishDetailPage, id);
    }

    @GetMapping("/reviews/{id}/extension")
    public Result<ReviewExtensionInfo> getExtraReviewInfo(@PathVariable("id") Long reviewId) {
        return dishService.extraReviewInfo(reviewId);
    }
}
