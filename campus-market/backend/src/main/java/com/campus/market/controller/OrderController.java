package com.campus.market.controller;

import com.campus.market.auth.UserContext;
import com.campus.market.common.PageResult;
import com.campus.market.common.Result;
import com.campus.market.entity.OrderCreateRequest;
import com.campus.market.entity.OrderVO;
import com.campus.market.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 订单接口（对应笔记：交易闭环 5.1；C 冻结契约第三节）
 * 身份统一从 UserContext 读取，不接收前端传入的 userId/buyerId/sellerId
 */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public Result<OrderVO> create(@Valid @RequestBody OrderCreateRequest request) {
        return Result.ok(orderService.createOrder(request, UserContext.getUserId()));
    }

    /** 精确路径 /mine 定义在 /{id} 之前，避免被路径变量匹配 */
    @GetMapping("/mine")
    public Result<PageResult<OrderVO>> mine(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "5") long size,
            @RequestParam(required = false) String status) {
        return Result.ok(orderService.pageMyOrders(page, size, status, UserContext.getUserId()));
    }

    @GetMapping("/{id}")
    public Result<OrderVO> detail(@PathVariable Long id) {
        return Result.ok(orderService.getOrder(id, UserContext.getUserId()));
    }

    @PostMapping("/{id}/cancel")
    public Result<OrderVO> cancel(@PathVariable Long id) {
        return Result.ok(orderService.cancelOrder(id, UserContext.getUserId()));
    }

    @PostMapping("/{id}/reject")
    public Result<OrderVO> reject(@PathVariable Long id) {
        return Result.ok(orderService.rejectOrder(id, UserContext.getUserId()));
    }

    @PostMapping("/{id}/confirm")
    public Result<OrderVO> confirm(@PathVariable Long id) {
        return Result.ok(orderService.confirmOrder(id, UserContext.getUserId()));
    }

    @PostMapping("/{id}/complete")
    public Result<OrderVO> complete(@PathVariable Long id) {
        return Result.ok(orderService.completeOrder(id, UserContext.getUserId()));
    }
}
