package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.exception.BizException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.List;

/** 使用 Redis 固定窗口限制公开 AI 总结接口的调用频率。 */
@Service
public class AiRateLimiter {
    private static final DefaultRedisScript<Long> INCREMENT_WITH_EXPIRE = new DefaultRedisScript<>("""
            local current = redis.call('INCR', KEYS[1])
            if current == 1 then
                redis.call('EXPIRE', KEYS[1], ARGV[1])
            end
            return current
            """, Long.class);

    private final StringRedisTemplate redisTemplate;
    private final long limit;

    public AiRateLimiter(StringRedisTemplate redisTemplate,
                         @Value("${app.ai.summary-rate-limit-per-minute:10}") long limit) {
        this.redisTemplate = redisTemplate;
        this.limit = limit;
    }

    public void checkSummaryRequest(String clientAddress) {
        check("ai-summary", clientAddress, "AI 总结");
    }

    public void checkAdviceRequest(String adminKey) {
        check("ai-advice", adminKey, "AI 管理建议");
    }

    private void check(String scene, String clientAddress, String label) {
        final Long count;
        try {
            count = redisTemplate.execute(INCREMENT_WITH_EXPIRE,
                    List.of("canteen:rate:" + scene + ":" + clientAddress), "60");
        } catch (Exception e) {
            // 付费模型接口在限流组件不可用时默认拒绝，避免失去成本保护。
            throw new BizException("AI 服务暂时不可用，请稍后重试", 503);
        }
        if (count == null || count > limit) {
            throw new BizException(label + "请求过于频繁，请稍后再试", 429);
        }
    }
}
