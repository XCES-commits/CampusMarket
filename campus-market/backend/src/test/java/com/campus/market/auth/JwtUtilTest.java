package com.campus.market.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * JWT 签发与校验单元测试（不依赖数据库）
 * 对应笔记：交易闭环 4.1/4.2；审查单①运行证据
 */
class JwtUtilTest {

    private static final String SECRET = "campus-market-dev-secret-please-change-in-prod";

    private final JwtUtil jwtUtil = new JwtUtil(SECRET, 86400);

    @Test
    void generateAndParseToken_shouldReturnUserId() {
        String token = jwtUtil.generateToken(1L, "seller_demo");
        assertEquals(1L, jwtUtil.parseUserId(token));
    }

    @Test
    void tamperedToken_shouldBeRejected() {
        String token = jwtUtil.generateToken(1L, "seller_demo");
        String tampered = token.substring(0, token.length() - 3) + "abc";
        assertNull(jwtUtil.parseUserId(tampered));
    }

    @Test
    void expiredToken_shouldBeRejected() {
        JwtUtil expiredUtil = new JwtUtil(SECRET, -10);
        String token = expiredUtil.generateToken(1L, "seller_demo");
        assertNull(jwtUtil.parseUserId(token));
    }

    @Test
    void blankOrMalformedToken_shouldBeRejected() {
        assertNull(jwtUtil.parseUserId(null));
        assertNull(jwtUtil.parseUserId(""));
        assertNull(jwtUtil.parseUserId("fake.token.here"));
    }
}
