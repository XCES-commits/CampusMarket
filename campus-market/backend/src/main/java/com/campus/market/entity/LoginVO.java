package com.campus.market.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/** 登录成功返回：token + 最小用户信息（对应笔记：交易闭环 4.1） */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginVO implements Serializable {

    private String token;
    private AuthUserVO user;
}
