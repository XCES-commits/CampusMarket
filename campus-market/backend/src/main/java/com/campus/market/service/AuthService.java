package com.campus.market.service;

import com.campus.market.entity.AuthUserVO;
import com.campus.market.entity.LoginRequest;
import com.campus.market.entity.LoginVO;
import com.campus.market.entity.RegisterRequest;

/**
 * 注册登录服务（对应笔记：交易闭环 4.1）
 */
public interface AuthService {

    AuthUserVO register(RegisterRequest request);

    LoginVO login(LoginRequest request);
}
