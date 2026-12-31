package com.spring.restaurantdishes.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.List;

/** 当前启用版本与正在重建版本；重建期间业务变更双写两个版本。 */
@Service
@RequiredArgsConstructor
public class KnowledgeIndexService {
    private static final String CURRENT_VERSION_KEY = "canteen:rag:index-version";
    private static final String REBUILDING_VERSION_KEY = "canteen:rag:rebuilding-version";
    private static final DefaultRedisScript<Long> COMPARE_AND_DELETE = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0
            """, Long.class);

    private final StringRedisTemplate redisTemplate;

    @Value("${app.ai.rag.index-version:1}")
    private int defaultVersion;

    public int currentVersion() {
        String value = redisTemplate.opsForValue().get(CURRENT_VERSION_KEY);
        return value == null ? defaultVersion : Integer.parseInt(value);
    }

    public Integer rebuildingVersion() {
        String value = redisTemplate.opsForValue().get(REBUILDING_VERSION_KEY);
        return value == null ? null : Integer.valueOf(value);
    }

    public void startRebuilding(int version) {
        redisTemplate.opsForValue().set(REBUILDING_VERSION_KEY, String.valueOf(version));
    }

    public void clearRebuilding(int version) {
        redisTemplate.execute(COMPARE_AND_DELETE, List.of(REBUILDING_VERSION_KEY), String.valueOf(version));
    }

    public void activate(int version) {
        redisTemplate.opsForValue().set(CURRENT_VERSION_KEY, String.valueOf(version));
    }
}
