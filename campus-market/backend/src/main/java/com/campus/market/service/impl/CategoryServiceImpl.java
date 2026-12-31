package com.campus.market.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.market.common.exception.BizException;
import com.campus.market.common.exception.ErrorCode;
import com.campus.market.entity.Category;
import com.campus.market.mapper.CategoryMapper;
import com.campus.market.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/** 分类服务实现（对应笔记：交易闭环 3.2） */
@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final CategoryMapper categoryMapper;

    @Override
    public List<Category> listEnabled() {
        LambdaQueryWrapper<Category> w = new LambdaQueryWrapper<>();
        w.eq(Category::getEnabled, 1).orderByAsc(Category::getSortOrder).orderByAsc(Category::getId);
        return categoryMapper.selectList(w);
    }

    @Override
    public void requireEnabled(Long categoryId) {
        if (categoryId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "分类不能为空");
        }
        Category category = categoryMapper.selectById(categoryId);
        if (category == null || !Integer.valueOf(1).equals(category.getEnabled())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "分类不存在或已禁用");
        }
    }
}
