package com.campus.market.controller;

import com.campus.market.auth.UserContext;
import com.campus.market.common.PageResult;
import com.campus.market.common.Result;
import com.campus.market.entity.Product;
import com.campus.market.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商品接口（基础五接口升级 + /mine + /off-shelf）
 * 对应笔记：交易闭环 3.1；C 冻结契约第三节
 */
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping
    public Result<PageResult<Product>> list(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "5") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long sellerId,
            @RequestParam(required = false) String status) {
        return Result.ok(productService.pageProducts(page, size, keyword, categoryId, category, sellerId, status));
    }

    /** 注意：精确路径 /mine 定义在 /{id} 之前，避免被路径变量匹配 */
    @GetMapping("/mine")
    public Result<PageResult<Product>> mine(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "5") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status) {
        return Result.ok(productService.pageMyProducts(page, size, keyword, status, UserContext.getUserId()));
    }

    @GetMapping("/{id}")
    public Result<Product> detail(@PathVariable Long id) {
        return Result.ok(productService.getById(id));
    }

    @PostMapping
    public Result<Product> create(@Valid @RequestBody Product product) {
        return Result.ok(productService.create(product, UserContext.getUserId()));
    }

    @PutMapping("/{id}")
    public Result<Product> update(@PathVariable Long id, @Valid @RequestBody Product product) {
        product.setId(id);
        return Result.ok(productService.update(product, UserContext.getUserId()));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        productService.delete(id, UserContext.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/off-shelf")
    public Result<Product> offShelf(@PathVariable Long id) {
        productService.offShelf(id, UserContext.getUserId());
        return Result.ok(productService.getById(id));
    }
}
