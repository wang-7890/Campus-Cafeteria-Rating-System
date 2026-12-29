package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.model.*;
import com.spring.restaurantdishes.model.VO.*;
import com.spring.restaurantdishes.model.DTO.DishDetailPage;
import com.spring.restaurantdishes.model.DTO.DishPage;
import com.spring.restaurantdishes.model.DataBase.Dish;

import java.util.List;

public interface DishService {
    PageBean<DishListItem> pageDishes(DishPage dishPage);

    List<DishListItem> Hotdishes(Number limit);

    Result DishDetail(Number id);

    Result<PageBean<ReviewItem>> getDishReviews(DishDetailPage dishDetailPage, Long id);

    void syncNewDishHotList(Dish dish);

    Result<DishExtensionInfo> extraDishInfo(Long dishId);

    Result<ReviewExtensionInfo> extraReviewInfo(Long reviewId);
}
