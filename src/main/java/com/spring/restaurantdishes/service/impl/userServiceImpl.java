package com.spring.restaurantdishes.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.spring.restaurantdishes.Mapper.userMapper;
import com.spring.restaurantdishes.config.BCryptConfig;
import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DataBase.User;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.enums.userStatus;
import com.spring.restaurantdishes.model.VO.RegisterVo;
import com.spring.restaurantdishes.service.userService;
import com.spring.restaurantdishes.utils.JwtUtil;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class userServiceImpl implements userService {
    @Autowired
    private userMapper userMapper;
    @Autowired
    private BCryptConfig bCryptConfig;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private StringRedisTemplate redisTemplate;

    @Override
    public Result register(String username, String password, String nickname) {
        QueryWrapper queryWrapper = QueryWrapper.create().where(User::getUsername).eq(username);
        User existingUser = userMapper.selectOneByQuery(queryWrapper);
        if (existingUser != null) {
            throw new BizException("用户名已存在", 409);
        }
        String pwd = bCryptConfig.passwordEncoder().encode(password);
        User newUser = new User();
        newUser.setUsername(username.strip());
        newUser.setPassword(pwd);
        newUser.setRole("USER");
        newUser.setNickname(nickname);
        newUser.setStatus(userStatus.ENABLED);
        userMapper.insert(newUser);
        return Result.successMessage("注册成功");
    }

    @Override
    public RegisterVo login(User user) {
        // 记录最近登录时间（管理端用户分页返回 lastLoginAt）
        User loginTimeUpdate = new User();
        loginTimeUpdate.setId(user.getId());
        loginTimeUpdate.setLastLoginAt(LocalDateTime.now());
        userMapper.update(loginTimeUpdate);

        String jti = UUID.randomUUID().toString();
        String token = JwtUtil.genToken(user.getId(), user.getRole(), jti);
        Map<String, Object> session = new HashMap<>();
        session.put("userId", user.getId());
        session.put("role", user.getRole());
        try {
            redisTemplate.opsForValue().set("canteen:session:" + jti, objectMapper.writeValueAsString(session),
                    Duration.ofHours(2));
            redisTemplate.opsForSet().add("canteen:user-sessions:" + user.getId(), jti);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("登录会话保存失败", exception);
        }
        RegisterVo registerVo = new RegisterVo();
        RegisterVo.userInfo userInfo = new RegisterVo.userInfo();
        userInfo.setId(user.getId());
        userInfo.setUsername(user.getUsername());
        userInfo.setNickname(user.getNickname());
        userInfo.setRole(user.getRole());
        registerVo.setToken(token);
        return registerVo;
    }

    @Override
    public void logout() {
        Map<String, Object> map = threadLocalUtils.get();
        String jti = (String) map.get("jti");
        Long userId = (Long) map.get("userId");
        redisTemplate.delete("canteen:session:" + jti);
        redisTemplate.opsForSet().remove("canteen:user-sessions:" + userId, jti);
    }

    @Override
    public Result<RegisterVo.userInfo> getDetail(Long userId) {
        QueryWrapper queryWrapper = QueryWrapper.create().where(User::getId).eq(userId);
        RegisterVo.userInfo userInfo = userMapper.selectOneByQueryAs(queryWrapper,RegisterVo.userInfo.class);
        return Result.success(userInfo);
    }
}
