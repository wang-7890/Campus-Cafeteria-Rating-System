package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.DataBase.User;
import com.spring.restaurantdishes.model.vo.RegisterVo;

public interface userService {
    Result register(String username,String password,String nickname);

    RegisterVo login(User user);

    void logout();

    Result<RegisterVo.userInfo> getDetail(Long userId);
}
