package com.campus.market.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.market.common.PageResult;
import com.campus.market.common.exception.BizException;
import com.campus.market.common.exception.ErrorCode;
import com.campus.market.entity.OrderCreateRequest;
import com.campus.market.entity.OrderVO;
import com.campus.market.entity.Product;
import com.campus.market.entity.TradeOrder;
import com.campus.market.mapper.ProductMapper;
import com.campus.market.mapper.TradeOrderMapper;
import com.campus.market.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 订单状态机与事务（对应笔记：交易闭环 5.1–5.3；C 冻结契约第四节）
 *
 * 合法转移（其余一律 409，越权 403）：
 *   待确认 --买家 cancel--> 已取消（商品：已锁定 → 在售）
 *   待确认 --卖家 reject--> 已拒绝（商品：已锁定 → 在售）
 *   待确认 --卖家 confirm--> 已确认（商品保持已锁定）
 *   已确认 --买家 complete--> 已完成（商品：已锁定 → 已售出）
 *
 * 下单在单个事务内先原子条件更新商品状态，再插入订单；affected=0 立即抛异常回滚，杜绝并发双卖。
 */
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private static final String PRODUCT_ON_SALE = "在售";
    private static final String PRODUCT_LOCKED = "已锁定";
    private static final String PRODUCT_SOLD = "已售出";

    private static final String ORDER_PENDING = "待确认";
    private static final String ORDER_CONFIRMED = "已确认";
    private static final String ORDER_COMPLETED = "已完成";
    private static final String ORDER_CANCELLED = "已取消";
    private static final String ORDER_REJECTED = "已拒绝";

    private final TradeOrderMapper tradeOrderMapper;
    private final ProductMapper productMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO createOrder(OrderCreateRequest request, Long buyerId) {
        requireUserId(buyerId);

        Product product = productMapper.selectById(request.getProductId());
        if (product == null || product.getDeleted() != null && product.getDeleted() == 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在");
        }
        Long sellerId = product.getSellerId();
        if (sellerId == null) {
            throw new BizException(ErrorCode.CONFLICT, "商品缺少卖家信息，无法下单");
        }
        if (buyerId.equals(sellerId)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不能给自己的商品下单");
        }
        if (!PRODUCT_ON_SALE.equals(product.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "商品当前不是「在售」状态，无法下单");
        }

        // 原子条件更新：只有仍处于「在售」时才能锁定，affected=0 立即回滚，杜绝并发双卖
        int affected = productMapper.compareAndSetStatus(product.getId(), PRODUCT_ON_SALE, PRODUCT_LOCKED);
        if (affected == 0) {
            throw new BizException(ErrorCode.CONFLICT, "商品已被锁定，无法重复下单");
        }

        LocalDateTime now = LocalDateTime.now();
        TradeOrder order = new TradeOrder();
        order.setProductId(product.getId());
        order.setBuyerId(buyerId);
        order.setSellerId(sellerId);
        order.setPriceSnapshot(product.getPrice());
        order.setStatus(ORDER_PENDING);
        order.setRemark(request.getRemark());
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        tradeOrderMapper.insert(order);
        return tradeOrderMapper.findDetailView(order.getId());
    }

    @Override
    public PageResult<OrderVO> pageMyOrders(long page, long size, String status, Long currentUserId) {
        Long userId = requireUserId(currentUserId);
        long safePage = Math.max(1, page);
        long safeSize = Math.max(1, Math.min(100, size));
        String st = StringUtils.hasText(status) ? status.trim() : null;
        return PageResult.of(tradeOrderMapper.pageMyOrders(new Page<>(safePage, safeSize), userId, st));
    }

    @Override
    public OrderVO getOrder(Long id, Long currentUserId) {
        Long userId = requireUserId(currentUserId);
        TradeOrder order = requireOrder(id);
        requireParty(order, userId);
        return tradeOrderMapper.findDetailView(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO cancelOrder(Long id, Long currentUserId) {
        return transition(id, currentUserId, Role.BUYER, ORDER_PENDING, ORDER_CANCELLED, PRODUCT_ON_SALE);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO rejectOrder(Long id, Long currentUserId) {
        return transition(id, currentUserId, Role.SELLER, ORDER_PENDING, ORDER_REJECTED, PRODUCT_ON_SALE);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO confirmOrder(Long id, Long currentUserId) {
        // 确认后商品保持「已锁定」，不下发商品状态变更
        return transition(id, currentUserId, Role.SELLER, ORDER_PENDING, ORDER_CONFIRMED, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO completeOrder(Long id, Long currentUserId) {
        return transition(id, currentUserId, Role.BUYER, ORDER_CONFIRMED, ORDER_COMPLETED, PRODUCT_SOLD);
    }

    private enum Role { BUYER, SELLER }

    /** 状态变更统一骨架：身份 → 状态 → 订单条件更新 → 商品联动；任一步失败整笔事务回滚 */
    private OrderVO transition(Long id, Long currentUserId, Role role,
                               String expectStatus, String targetStatus, String targetProductStatus) {
        Long userId = requireUserId(currentUserId);
        TradeOrder order = requireOrder(id);
        requireRole(order, userId, role);
        if (!expectStatus.equals(order.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "订单状态不允许该操作");
        }

        int affected = tradeOrderMapper.compareAndSetStatus(id, expectStatus, targetStatus);
        if (affected == 0) {
            throw new BizException(ErrorCode.CONFLICT, "订单状态已变化，请刷新后重试");
        }

        if (targetProductStatus != null) {
            int productAffected = productMapper.compareAndSetStatus(
                    order.getProductId(), PRODUCT_LOCKED, targetProductStatus);
            if (productAffected == 0) {
                throw new BizException(ErrorCode.CONFLICT, "商品状态已变化，操作已回滚，请刷新后重试");
            }
        }
        return tradeOrderMapper.findDetailView(id);
    }

    private Long requireUserId(Long userId) {
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录或登录已过期");
        }
        return userId;
    }

    private TradeOrder requireOrder(Long id) {
        TradeOrder order = tradeOrderMapper.selectById(id);
        if (order == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        return order;
    }

    private void requireParty(TradeOrder order, Long userId) {
        if (!userId.equals(order.getBuyerId()) && !userId.equals(order.getSellerId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权查看他人订单");
        }
    }

    private void requireRole(TradeOrder order, Long userId, Role role) {
        Long expected = role == Role.BUYER ? order.getBuyerId() : order.getSellerId();
        if (!userId.equals(expected)) {
            throw new BizException(ErrorCode.FORBIDDEN,
                    role == Role.BUYER ? "仅买家可执行此操作" : "仅卖家可执行此操作");
        }
    }
}
