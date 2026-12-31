package com.spring.restaurantdishes.utils;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;


@Component
public class JwtUtil {
    private static String key;

    @Value("${app.security.jwt.secret:}")
    public void setKey(String configuredKey) {
        if (configuredKey == null || configuredKey.strip().length() < 32) {
            throw new IllegalStateException("app.security.jwt.secret 必须配置为至少 32 个字符的随机密钥");
        }
        key = configuredKey.strip();
    }

    public static String genToken(Number userId,String role,String jti) {
        Instant now = Instant.now();
        return JWT.create()
                .withSubject(String.valueOf(userId))
                .withClaim("role", role)
                .withJWTId(jti)
                .withIssuedAt(Date.from(now))
                .withExpiresAt(Date.from(now.plus(2, ChronoUnit.HOURS)))
                .sign(Algorithm.HMAC256(key));
    }

    public static DecodedJWT parseToken(String token) {
        return JWT.require(Algorithm.HMAC256(key))
                .build().verify(token);
    }
}