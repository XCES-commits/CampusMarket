package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.market.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 用户数据访问（对应笔记：交易闭环 4.1）
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {

    @Select("SELECT id, username, password_hash, nickname, created_at FROM `user` WHERE username = #{username}")
    User findByUsername(@Param("username") String username);
}
