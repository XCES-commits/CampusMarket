package com.campus.market.auth;

/**
 * 当前登录用户上下文（A2 接入 token 后使用）
 * 所有 userId/sellerId/buyerId 都从 token 解析后放入此处，不信任前端传参
 */
public final class UserContext {

    private static final ThreadLocal<Long> CURRENT_USER_ID = new ThreadLocal<>();

    private UserContext() {
    }

    public static void setUserId(Long userId) {
        CURRENT_USER_ID.set(userId);
    }

    public static Long getUserId() {
        return CURRENT_USER_ID.get();
    }

    public static void clear() {
        CURRENT_USER_ID.remove();
    }
}
