package com.campus.market.service;

import com.campus.market.auth.JwtUtil;
import com.campus.market.common.exception.BizException;
import com.campus.market.common.exception.ErrorCode;
import com.campus.market.entity.AuthUserVO;
import com.campus.market.entity.LoginRequest;
import com.campus.market.entity.LoginVO;
import com.campus.market.entity.RegisterRequest;
import com.campus.market.entity.User;
import com.campus.market.mapper.UserMapper;
import com.campus.market.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 注册登录服务单元测试（不依赖数据库）
 * 对应笔记：交易闭环 4.1；审查单①运行证据
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String SECRET = "campus-market-dev-secret-please-change-in-prod";

    @Mock
    private UserMapper userMapper;

    @Spy
    private JwtUtil jwtUtil = new JwtUtil(SECRET, 86400);

    @InjectMocks
    private AuthServiceImpl authService;

    @Test
    void register_shouldEncodePasswordAndReturnSafeUser() {
        RegisterRequest req = new RegisterRequest();
        req.setUsername("student_demo");
        req.setPassword("123456");
        req.setNickname("测试同学");
        when(userMapper.findByUsername("student_demo")).thenReturn(null);

        AuthUserVO vo = authService.register(req);

        assertEquals("student_demo", vo.getUsername());
        assertEquals("测试同学", vo.getNickname());
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).insert(captor.capture());
        User saved = captor.getValue();
        assertNotEquals("123456", saved.getPasswordHash());
        assertTrue(new BCryptPasswordEncoder().matches("123456", saved.getPasswordHash()));
    }

    @Test
    void register_duplicateUsername_shouldThrow409() {
        RegisterRequest req = new RegisterRequest();
        req.setUsername("seller_demo");
        req.setPassword("123456");
        when(userMapper.findByUsername("seller_demo")).thenReturn(new User());

        BizException ex = assertThrows(BizException.class, () -> authService.register(req));
        assertEquals(ErrorCode.CONFLICT, ex.getCode());
        verify(userMapper, never()).insert(any(User.class));
    }

    @Test
    void login_correctPassword_shouldReturnTokenAndUser() {
        User user = new User();
        user.setId(1L);
        user.setUsername("seller_demo");
        user.setPasswordHash(new BCryptPasswordEncoder().encode("123456"));
        user.setNickname("校园卖家小林");
        when(userMapper.findByUsername("seller_demo")).thenReturn(user);

        LoginRequest req = new LoginRequest();
        req.setUsername("seller_demo");
        req.setPassword("123456");
        LoginVO vo = authService.login(req);

        assertNotNull(vo.getToken());
        assertEquals(1L, jwtUtil.parseUserId(vo.getToken()));
        assertEquals(1L, vo.getUser().getId());
        assertEquals("校园卖家小林", vo.getUser().getNickname());
    }

    @Test
    void login_wrongPasswordOrUnknownUser_shouldThrow401() {
        User user = new User();
        user.setPasswordHash(new BCryptPasswordEncoder().encode("123456"));
        when(userMapper.findByUsername("seller_demo")).thenReturn(user);

        LoginRequest wrong = new LoginRequest();
        wrong.setUsername("seller_demo");
        wrong.setPassword("wrong");
        assertEquals(ErrorCode.UNAUTHORIZED,
                assertThrows(BizException.class, () -> authService.login(wrong)).getCode());

        LoginRequest unknown = new LoginRequest();
        unknown.setUsername("not_exist");
        unknown.setPassword("123456");
        assertEquals(ErrorCode.UNAUTHORIZED,
                assertThrows(BizException.class, () -> authService.login(unknown)).getCode());
    }
}
