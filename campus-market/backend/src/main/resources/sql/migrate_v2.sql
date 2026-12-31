-- ============================================================================
-- 校园二手交易平台 · 进阶阶段四表迁移脚本（A 维护）
-- 对应笔记：交易闭环 2.1–2.3；C 冻结契约《01-需求范围单与冻结契约.md》第二节
-- ----------------------------------------------------------------------------
-- 执行顺序：先执行 init.sql（基础阶段 12 条商品）→ 再执行本脚本 → 再执行 seed_v2.sql
-- 是否 DROP：不 DROP DATABASE、不 DROP product 旧表，保留基础阶段 12 条商品与原有主键
-- 幂等性：可重复执行；已存在的表/列/索引/外键会自动跳过
-- 回退方式：进阶阶段回退基础阶段只需删除外键与 product 新增列（见文件末尾注释），
--           或重新执行 init.sql 重建 product 表（会清空进阶阶段的 user/category/trade_order
--           关联数据，执行前请先备份数据库）
-- ============================================================================

USE campus_market;

-- 1. 用户表：同一用户可同时是买家和卖家；绝不保存明文密码
CREATE TABLE IF NOT EXISTS `user` (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username      VARCHAR(50)  NOT NULL COMMENT '用户名（唯一，3-50 字符）',
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码哈希，接口绝不返回',
    nickname      VARCHAR(50)  DEFAULT NULL COMMENT '昵称，页面仅展示昵称',
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- 2. 分类表：预置 5 个分类；enabled=0 不可用于新发布
CREATE TABLE IF NOT EXISTS category (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    name       VARCHAR(50) NOT NULL COMMENT '分类名称（唯一）',
    sort_order INT         NOT NULL DEFAULT 0 COMMENT '排序号',
    enabled    TINYINT     NOT NULL DEFAULT 1 COMMENT '是否启用：1 启用，0 禁用',
    PRIMARY KEY (id),
    UNIQUE KEY uk_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='商品分类表';

-- 3. 商品表升级：新增 seller_id / category_id 与索引
--    旧 category 字符串列保留仅用于回退兼容，业务代码不再映射该列，故放开非空约束
ALTER TABLE product MODIFY COLUMN category VARCHAR(50) NULL DEFAULT NULL
    COMMENT '基础阶段分类字符串（仅回退兼容，业务不使用）';
SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product' AND COLUMN_NAME = 'seller_id') = 0,
    'ALTER TABLE product ADD COLUMN seller_id BIGINT NULL COMMENT ''卖家用户 ID'' AFTER description',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product' AND COLUMN_NAME = 'category_id') = 0,
    'ALTER TABLE product ADD COLUMN category_id BIGINT NULL COMMENT ''分类 ID'' AFTER seller_id',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.STATISTICS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product' AND INDEX_NAME = 'idx_seller_id') = 0,
    'ALTER TABLE product ADD INDEX idx_seller_id (seller_id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.STATISTICS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product' AND INDEX_NAME = 'idx_category_id') = 0,
    'ALTER TABLE product ADD INDEX idx_category_id (category_id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

ALTER TABLE product MODIFY COLUMN status VARCHAR(10) NOT NULL DEFAULT '在售'
    COMMENT '状态：在售/已锁定/已售出/已下架';

-- 4. 订单表：保存买卖双方与下单时的价格快照
CREATE TABLE IF NOT EXISTS trade_order (
    id             BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键',
    product_id     BIGINT         NOT NULL COMMENT '商品 ID',
    buyer_id       BIGINT         NOT NULL COMMENT '买家用户 ID',
    seller_id      BIGINT         NOT NULL COMMENT '卖家用户 ID',
    price_snapshot DECIMAL(10, 2) NOT NULL COMMENT '下单时价格快照，后续改价不影响订单',
    status         VARCHAR(10)    NOT NULL DEFAULT '待确认'
                   COMMENT '状态：待确认/已确认/已完成/已取消/已拒绝',
    remark         VARCHAR(255)   DEFAULT NULL COMMENT '买家备注',
    created_at     DATETIME       DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at     DATETIME       DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_buyer_id (buyer_id),
    KEY idx_seller_id (seller_id),
    KEY idx_product_status (product_id, status),
    CONSTRAINT chk_order_price_positive CHECK (price_snapshot > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='交易订单表';

-- 5. 外键与非空约束在 seed_v2.sql 填充数据后启用，便于按顺序迁移旧数据
