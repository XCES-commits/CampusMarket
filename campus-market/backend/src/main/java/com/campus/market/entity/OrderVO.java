package com.campus.market.entity;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单展示视图：订单字段 + 商品标题 + 买卖双方昵称（对应 C 冻结契约第三节）
 * 不返回密码哈希等隐私字段
 */
@Data
public class OrderVO implements Serializable {

    private Long id;
    private Long productId;
    private String productTitle;
    private Long buyerId;
    private String buyerNickname;
    private Long sellerId;
    private String sellerNickname;
    private BigDecimal priceSnapshot;
    private String status;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
