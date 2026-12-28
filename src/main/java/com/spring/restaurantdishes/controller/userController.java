package com.spring.restaurantdishes.controller;

import com.mybatisflex.core.query.QueryWrapper;
import com.spring.restaurantdishes.Mapper.userMapper;
import com.spring.restaurantdishes.config.BCryptConfig;
import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.LoginRequest;
import com.spring.restaurantdishes.model.DTO.RegisterRequest;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.DataBase.user;
import com.spring.restaurantdishes.model.enums.userStatus;
import com.spring.restaurantdishes.model.vo.RegisterVo;
import com.spring.restaurantdishes.service.userService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class userController {
    @Autowired
    private userService userService;
    @Autowired
    private userMapper usermapper;
    @Autowired
    private BCryptConfig bCryptConfig;

    @PostMapping("/auth/register")
    public Result<Void> register(@Validated @RequestBody RegisterRequest request) {
        return userService.register(
                request.getUsername(),
                request.getPassword(),
                request.getNickname());
    }

    @PostMapping("/auth/login")
    public Result<RegisterVo> login(@Validated @RequestBody LoginRequest request) {
        QueryWrapper queryWrapper = QueryWrapper.create().where(user::getUsername).eq(request.getUsername());
        user account = usermapper.selectOneByQuery(queryWrapper);
        if (account == null || !bCryptConfig.matches(request.getPassword(), account.getPassword())) {
            throw new BizException("用户名或密码错误", 400);
        }
        if (account.getStatus() == userStatus.DISABLED) {
            throw new BizException("账号已被禁用", 403);
        }
        return Result.success(userService.login(account));
    }

    @PostMapping("/auth/logout")
    public Result<Void> logout() {
        userService.logout();
        return Result.successMessage("退出成功");
    }

    @GetMapping("/auth/me")
    public Result<RegisterVo.userInfo> getDetails() {
        Map<String, Object> claim = threadLocalUtils.get();
        return userService.getDetail((Long) claim.get("userId"));
    }
}
