package com.campus.market.service;

import com.campus.market.common.PageResult;
import com.campus.market.entity.OrderCreateRequest;
import com.campus.market.entity.OrderVO;

/**
 * 订单业务接口（对应笔记：交易闭环 5.1；C 冻结契约第三节）
 * 所有身份一律取 UserContext 中的 userId，不接受前端传 buyerId/sellerId
 */
public interface OrderService {

    /** 下单：事务内原子锁定商品并生成「待确认」订单 */
    OrderVO createOrder(OrderCreateRequest request, Long buyerId);

    /** 我的订单：买家视角按 buyer_id、卖家视角按 seller_id */
    PageResult<OrderVO> pageMyOrders(long page, long size, String status, Long currentUserId);

    /** 订单详情：仅订单当事人可查看 */
    OrderVO getOrder(Long id, Long currentUserId);

    /** 买家取消：待确认 → 已取消，商品回「在售」 */
    OrderVO cancelOrder(Long id, Long currentUserId);

    /** 卖家拒绝：待确认 → 已拒绝，商品回「在售」 */
    OrderVO rejectOrder(Long id, Long currentUserId);

    /** 卖家确认：待确认 → 已确认，商品保持「已锁定」 */
    OrderVO confirmOrder(Long id, Long currentUserId);

    /** 买家完成：已确认 → 已完成，商品 → 「已售出」 */
    OrderVO completeOrder(Long id, Long currentUserId);
}
