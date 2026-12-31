package com.campus.market.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.campus.market.common.PageResult;
import com.campus.market.common.exception.BizException;
import com.campus.market.common.exception.ErrorCode;
import com.campus.market.entity.Category;
import com.campus.market.entity.Product;
import com.campus.market.mapper.CategoryMapper;
import com.campus.market.mapper.ProductMapper;
import com.campus.market.service.CategoryService;
import com.campus.market.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 商品业务逻辑：卖家归属、分类关联、四态状态、我的商品、下架与归属校验
 * 对应笔记：交易闭环 3.1/3.2、5.2；C 冻结契约第三节
 */
@Service
@RequiredArgsConstructor
public class ProductServiceImpl extends ServiceImpl<ProductMapper, Product> implements ProductService {

    private final CategoryService categoryService;
    private final CategoryMapper categoryMapper;

    @Override
    public PageResult<Product> pageProducts(long page, long size, String keyword, Long categoryId,
                                            String category, Long sellerId, String status) {
        long safePage = Math.max(1, page);
        long safeSize = Math.max(1, Math.min(100, size));
        Long resolvedCategoryId = resolveCategoryId(categoryId, category);
        String kw = StringUtils.hasText(keyword) ? keyword.trim() : null;
        String st = StringUtils.hasText(status) ? status.trim() : null;

        IPage<Product> result = baseMapper.pageProductView(
                new Page<>(safePage, safeSize), kw, resolvedCategoryId, sellerId, st);
        return PageResult.of(result);
    }

    @Override
    public PageResult<Product> pageMyProducts(long page, long size, String keyword,
                                              String status, Long currentUserId) {
        // 强制按当前 token 的 seller_id 查询，不接受前端指定 sellerId
        return pageProducts(page, size, keyword, null, null, requireUserId(currentUserId), status);
    }

    @Override
    public Product getById(Long id) {
        Product product = baseMapper.findDetailView(id);
        if (product == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在");
        }
        return product;
    }

    @Override
    public Product create(Product product, Long currentUserId) {
        Long sellerId = requireUserId(currentUserId);
        categoryService.requireEnabled(product.getCategoryId());

        // sellerId 与初始状态一律由后端决定，忽略前端传值
        product.setId(null);
        product.setSellerId(sellerId);
        product.setStatus("在售");
        product.setDeleted(null);
        product.setCategoryName(null);
        product.setSellerNickname(null);
        LocalDateTime now = LocalDateTime.now();
        product.setCreatedAt(now);
        product.setUpdatedAt(now);
        baseMapper.insert(product);
        return getById(product.getId());
    }

    @Override
    public Product update(Product product, Long currentUserId) {
        Long userId = requireUserId(currentUserId);
        Product existing = getById(product.getId());
        requireOwner(existing, userId);
        categoryService.requireEnabled(product.getCategoryId());

        // 禁止通过 PUT 篡改 sellerId、status、deleted 与创建时间
        product.setSellerId(existing.getSellerId());
        product.setStatus(existing.getStatus());
        product.setDeleted(null);
        product.setCreatedAt(existing.getCreatedAt());
        product.setUpdatedAt(LocalDateTime.now());
        product.setCategoryName(null);
        product.setSellerNickname(null);
        baseMapper.updateById(product);
        return getById(product.getId());
    }

    @Override
    public void delete(Long id, Long currentUserId) {
        Product existing = getById(id);
        requireOwner(existing, requireUserId(currentUserId));
        if (baseMapper.countActiveOrders(id) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "商品存在有效订单，不能删除");
        }
        baseMapper.deleteById(id);
    }

    @Override
    public void offShelf(Long id, Long currentUserId) {
        Product existing = getById(id);
        requireOwner(existing, requireUserId(currentUserId));
        if (!"在售".equals(existing.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "仅「在售」商品可下架");
        }
        if (baseMapper.countActiveOrders(id) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "商品存在有效订单，不能下架");
        }
        int affected = baseMapper.compareAndSetStatus(id, "在售", "已下架");
        if (affected == 0) {
            throw new BizException(ErrorCode.CONFLICT, "商品状态已变化，请刷新后重试");
        }
    }

    private Long requireUserId(Long currentUserId) {
        if (currentUserId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录或登录已过期");
        }
        return currentUserId;
    }

    private void requireOwner(Product product, Long currentUserId) {
        if (!currentUserId.equals(product.getSellerId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权操作他人商品");
        }
    }

    /** 兼容基础阶段按分类名称字符串筛选；找不到分类时返回 -1 使结果为空 */
    private Long resolveCategoryId(Long categoryId, String category) {
        if (categoryId != null) {
            return categoryId;
        }
        if (!StringUtils.hasText(category)) {
            return null;
        }
        LambdaQueryWrapper<Category> w = new LambdaQueryWrapper<>();
        w.eq(Category::getName, category.trim()).last("LIMIT 1");
        Category found = categoryMapper.selectOne(w);
        return found == null ? -1L : found.getId();
    }
}
