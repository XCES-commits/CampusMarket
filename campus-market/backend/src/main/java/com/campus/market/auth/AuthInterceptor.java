package com.campus.market.auth;

import com.campus.market.common.Result;
import com.campus.market.common.exception.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 轻量登录拦截器（对应笔记：交易闭环 4.1/4.2）
 * 白名单口径一次写全，供 B/C 对接：
 *   /api/hello、/api/auth/**、GET /api/products、GET /api/products/{id}、GET /api/categories 放行；
 *   POST/PUT/DELETE /api/products、/api/products/mine、/off-shelf、/api/orders/**、/api/ai/publish-assist 需登录。
 * 身份一律从 token 解析写入 UserContext，不信任前端传来的 userId/sellerId/buyerId。
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        String path = request.getRequestURI();
        String method = request.getMethod();

        if (isPublic(path, method)) {
            return true;
        }

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ") || header.length() <= 7) {
            writeUnauthorized(response, "未登录或登录已过期");
            return false;
        }

        Long userId = jwtUtil.parseUserId(header.substring(7));
        if (userId == null) {
            writeUnauthorized(response, "未登录或登录已过期");
            return false;
        }
        UserContext.setUserId(userId);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }

    private boolean isPublic(String path, String method) {
        if (path.equals("/api/hello") || path.startsWith("/api/auth/")) {
            return true;
        }
        if (path.equals("/api/categories") && "GET".equalsIgnoreCase(method)) {
            return true;
        }
        if (path.equals("/api/products") && "GET".equalsIgnoreCase(method)) {
            return true;
        }
        return path.matches("^/api/products/\\d+$") && "GET".equalsIgnoreCase(method);
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        byte[] body = objectMapper.writeValueAsBytes(Result.fail(ErrorCode.UNAUTHORIZED, message));
        response.getOutputStream().write(body);
    }
}
