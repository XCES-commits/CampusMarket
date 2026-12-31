package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.market.entity.Category;
import org.apache.ibatis.annotations.Mapper;

/** 分类数据访问（对应笔记：交易闭环 3.2） */
@Mapper
public interface CategoryMapper extends BaseMapper<Category> {
}
