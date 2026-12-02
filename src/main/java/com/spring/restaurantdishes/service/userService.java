package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.DataBase.user;
import com.spring.restaurantdishes.model.vo.RegisterVo;

import java.util.Map;

public interface userService {
    Result register(String username,String password,String nickname);

    RegisterVo login(user user);

    void logout();

    Result<RegisterVo.userInfo> getDetail(Long userId);
}
