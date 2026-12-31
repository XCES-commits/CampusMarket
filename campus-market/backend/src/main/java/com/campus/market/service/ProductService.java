package com.campus.market.service;

import com.campus.market.common.PageResult;
import com.campus.market.entity.Product;

/**
 * 商品业务接口（对应笔记：交易闭环 3.1/3.2）
 */
public interface ProductService {

    PageResult<Product> pageProducts(long page, long size, String keyword, Long categoryId,
                                     String category, Long sellerId, String status);

    PageResult<Product> pageMyProducts(long page, long size, String keyword, String status, Long currentUserId);

    Product getById(Long id);

    Product create(Product product, Long currentUserId);

    Product update(Product product, Long currentUserId);

    void delete(Long id, Long currentUserId);

    void offShelf(Long id, Long currentUserId);
}
