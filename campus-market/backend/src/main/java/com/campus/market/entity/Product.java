package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品实体（进阶阶段：卖家、分类与四态状态）
 * 对应笔记：交易闭环 2.2、3.1；C 冻结契约第二/三节
 * categoryName / sellerNickname 为 join 查询出的展示字段，不映射数据库列
 */
@Data
@TableName("product")
public class Product implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    @NotBlank(message = "商品名称不能为空")
    @Size(max = 100, message = "商品名称不能超过 100 个字符")
    private String title;

    @NotNull(message = "分类不能为空")
    private Long categoryId;

    @NotNull(message = "价格不能为空")
    @DecimalMin(value = "0.01", message = "价格必须大于 0")
    @Digits(integer = 8, fraction = 2, message = "价格最多两位小数")
    private BigDecimal price;

    @NotBlank(message = "成色不能为空")
    @Pattern(regexp = "全新|九成新|八成新|七成新|六成新", message = "成色必须是：全新/九成新/八成新/七成新/六成新")
    @TableField("condition_label")
    private String conditionLabel;

    @Size(max = 500, message = "描述不能超过 500 个字符")
    private String description;

    /** 卖家 ID 由 token 解析，禁止信任前端传值 */
    @TableField("seller_id")
    private Long sellerId;

    @Pattern(regexp = "在售|已锁定|已售出|已下架", message = "状态只能是在售/已锁定/已售出/已下架")
    private String status;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;

    @TableField(exist = false)
    private String categoryName;

    @TableField(exist = false)
    private String sellerNickname;
}
