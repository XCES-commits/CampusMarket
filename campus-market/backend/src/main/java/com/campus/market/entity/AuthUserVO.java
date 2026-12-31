package com.campus.market.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/** 最小用户信息，绝不包含 password_hash（对应笔记：交易闭环 4.1） */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthUserVO implements Serializable {

    private Long id;
    private String username;
    private String nickname;

    public static AuthUserVO from(User user) {
        String nickname = (user.getNickname() == null || user.getNickname().isBlank())
                ? user.getUsername() : user.getNickname();
        return new AuthUserVO(user.getId(), user.getUsername(), nickname);
    }
}
