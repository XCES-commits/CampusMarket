package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 交易订单实体，对应 trade_order 表（对应笔记：交易闭环 2.2；C 冻结契约第二节）
 * 状态：待确认 / 已确认 / 已完成 / 已取消 / 已拒绝
 */
@Data
@TableName("trade_order")
public class TradeOrder implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("product_id")
    private Long productId;

    @TableField("buyer_id")
    private Long buyerId;

    @TableField("seller_id")
    private Long sellerId;

    /** 下单时商品价格快照，后续改价不影响订单 */
    @TableField("price_snapshot")
    private BigDecimal priceSnapshot;

    private String status;

    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
