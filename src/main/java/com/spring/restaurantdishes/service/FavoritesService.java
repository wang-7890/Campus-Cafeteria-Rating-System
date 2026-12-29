package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.model.DTO.FavoritePageDTO;
import com.spring.restaurantdishes.model.DTO.SavePreferenceDTO;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.FavoriteDishVO;
import com.spring.restaurantdishes.model.VO.PreferenceVo;

public interface FavoritesService {
    Result<Void> addFavorite(Long dishId, Long userId);

    Result<Void> removeFavorite(Long dishId, Long userId);

    Result<PageBean<FavoriteDishVO>> getFavoriteDish(Long userId, FavoritePageDTO request);

    Result<PreferenceVo> getPreference(Long userId);

    Result<Void> savePreference(Long userId, SavePreferenceDTO request);
}
