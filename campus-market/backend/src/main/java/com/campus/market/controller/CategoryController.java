package com.campus.market.controller;

import com.campus.market.common.Result;
import com.campus.market.entity.Category;
import com.campus.market.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 分类列表接口，公开访问（对应笔记：交易闭环 3.2；C 冻结契约第三节） */
@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public Result<List<Category>> list() {
        return Result.ok(categoryService.listEnabled());
    }
}
