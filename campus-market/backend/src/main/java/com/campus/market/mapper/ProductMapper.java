package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.entity.Product;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 商品数据访问接口（对应笔记：交易闭环 3.1/3.2、5.3）
 * 列表/详情用 LEFT JOIN 一次性带出分类名与卖家昵称，避免 N+1 查询
 */
@Mapper
public interface ProductMapper extends BaseMapper<Product> {

    /**
     * 预留给 C（订单模块）的原子条件更新：仅在原状态等于 expectStatus 时才改为 targetStatus。
     * 返回受影响行数，为 0 表示已被他人下单/状态已变化，C 应在事务中抛业务异常并回滚。
     * 进阶阶段迁移到 seller_id/category_id 后本方法仍可直接使用，C 无需修改本文件。
     */
    @Update("UPDATE product SET status = #{targetStatus}, updated_at = NOW() "
            + "WHERE id = #{id} AND status = #{expectStatus} AND deleted = 0")
    int compareAndSetStatus(@Param("id") Long id,
                            @Param("expectStatus") String expectStatus,
                            @Param("targetStatus") String targetStatus);

    /** 列表视图：分页筛选并一次性 join 分类名与卖家昵称 */
    @Select("""
            SELECT p.id, p.title, p.category_id, p.price, p.condition_label, p.description,
                   p.seller_id, p.status, p.created_at, p.updated_at, p.deleted,
                   c.name AS category_name, u.nickname AS seller_nickname
            FROM product p
            LEFT JOIN category c ON c.id = p.category_id
            LEFT JOIN `user` u ON u.id = p.seller_id
            WHERE p.deleted = 0
              AND (#{keyword} IS NULL OR #{keyword} = '' OR p.title LIKE CONCAT('%', #{keyword}, '%')
                   OR p.description LIKE CONCAT('%', #{keyword}, '%'))
              AND (#{categoryId} IS NULL OR p.category_id = #{categoryId})
              AND (#{sellerId} IS NULL OR p.seller_id = #{sellerId})
              AND (#{status} IS NULL OR #{status} = '' OR p.status = #{status})
            ORDER BY p.created_at DESC, p.id DESC
            """)
    IPage<Product> pageProductView(IPage<Product> page,
                                   @Param("keyword") String keyword,
                                   @Param("categoryId") Long categoryId,
                                   @Param("sellerId") Long sellerId,
                                   @Param("status") String status);

    /** 详情视图：含 categoryName / sellerNickname */
    @Select("""
            SELECT p.id, p.title, p.category_id, p.price, p.condition_label, p.description,
                   p.seller_id, p.status, p.created_at, p.updated_at, p.deleted,
                   c.name AS category_name, u.nickname AS seller_nickname
            FROM product p
            LEFT JOIN category c ON c.id = p.category_id
            LEFT JOIN `user` u ON u.id = p.seller_id
            WHERE p.id = #{id} AND p.deleted = 0
            """)
    Product findDetailView(@Param("id") Long id);

    /** 统计该商品的有效订单数（待确认/已确认），用于禁止下架/删除 */
    @Select("SELECT COUNT(*) FROM trade_order WHERE product_id = #{productId} "
            + "AND status IN ('待确认', '已确认')")
    int countActiveOrders(@Param("productId") Long productId);
}
