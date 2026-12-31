package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.entity.OrderVO;
import com.campus.market.entity.TradeOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 订单数据访问（对应笔记：交易闭环 5.2/5.3；C 冻结契约第三、四节）
 * 详情与列表用 LEFT JOIN 一次性带出商品标题与买卖双方昵称，不返回 password_hash
 */
@Mapper
public interface TradeOrderMapper extends BaseMapper<TradeOrder> {

    /** 原子条件更新订单状态，仅在原状态等于 expectStatus 时流转，防止并发重复操作 */
    @Update("UPDATE trade_order SET status = #{targetStatus}, updated_at = NOW() "
            + "WHERE id = #{id} AND status = #{expectStatus}")
    int compareAndSetStatus(@Param("id") Long id,
                            @Param("expectStatus") String expectStatus,
                            @Param("targetStatus") String targetStatus);

    /** 订单详情视图 */
    @Select("""
            SELECT o.id, o.product_id, p.title AS product_title,
                   o.buyer_id, ub.nickname AS buyer_nickname,
                   o.seller_id, us.nickname AS seller_nickname,
                   o.price_snapshot, o.status, o.remark, o.created_at, o.updated_at
            FROM trade_order o
            LEFT JOIN product p ON p.id = o.product_id
            LEFT JOIN `user` ub ON ub.id = o.buyer_id
            LEFT JOIN `user` us ON us.id = o.seller_id
            WHERE o.id = #{id}
            """)
    OrderVO findDetailView(@Param("id") Long id);

    /** 我的订单分页视图：buyer_id 或 seller_id 为当前用户，可按状态筛选 */
    @Select("""
            SELECT o.id, o.product_id, p.title AS product_title,
                   o.buyer_id, ub.nickname AS buyer_nickname,
                   o.seller_id, us.nickname AS seller_nickname,
                   o.price_snapshot, o.status, o.remark, o.created_at, o.updated_at
            FROM trade_order o
            LEFT JOIN product p ON p.id = o.product_id
            LEFT JOIN `user` ub ON ub.id = o.buyer_id
            LEFT JOIN `user` us ON us.id = o.seller_id
            WHERE (o.buyer_id = #{userId} OR o.seller_id = #{userId})
              AND (#{status} IS NULL OR #{status} = '' OR o.status = #{status})
            ORDER BY o.created_at DESC, o.id DESC
            """)
    IPage<OrderVO> pageMyOrders(IPage<OrderVO> page,
                                @Param("userId") Long userId,
                                @Param("status") String status);
}
