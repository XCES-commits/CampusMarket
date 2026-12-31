package com.campus.market.service;

import com.campus.market.entity.Category;

import java.util.List;

/** 分类查询服务（对应笔记：交易闭环 3.2） */
public interface CategoryService {

    /** 仅返回启用中的分类，按 sort_order 升序 */
    List<Category> listEnabled();

    /** 校验分类存在且 enabled=1，否则抛 400 */
    void requireEnabled(Long categoryId);
}
