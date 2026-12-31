-- ============================================================================
-- 校园二手交易平台 · 进阶阶段种子与约束启用脚本（A 维护）
-- 对应笔记：交易闭环 2.3；C 冻结契约《01-需求范围单与冻结契约.md》第二节
-- 前置：已执行 init.sql 与 migrate_v2.sql
-- 幂等性：可重复执行，不会重复插入分类/用户/订单
-- 演示账号（仅教学环境）：buyer_demo / seller_demo，密码均为 123456（BCrypt 存储）
-- 进阶库验收基线：12 条商品 = 在售 9 / 已锁定 1 / 已售出 1 / 已下架 1；5 分类；2 订单
-- ============================================================================

USE campus_market;

-- 1. 分类主数据：5 个分类（基础 12 条商品分布在其中 4 个分类）
INSERT IGNORE INTO category (id, name, sort_order, enabled) VALUES
(1, '数码',     1, 1),
(2, '图书',     2, 1),
(3, '生活用品', 3, 1),
(4, '运动户外', 4, 1),
(5, '乐器文创', 5, 1);

-- 2. 演示用户：密码 123456 的 BCrypt 哈希，接口绝不返回 password_hash
INSERT IGNORE INTO `user` (id, username, password_hash, nickname, created_at) VALUES
(1, 'seller_demo', '$2a$10$MGCwFupl7UYdBCKXecoe0.0UjUZbk5o1P8otFYqBn2Bzwx0cFhhAW', '校园卖家小林', '2026-09-01 09:00:00'),
(2, 'buyer_demo',  '$2a$10$MGCwFupl7UYdBCKXecoe0.0UjUZbk5o1P8otFYqBn2Bzwx0cFhhAW', '校园买家小陈', '2026-09-01 09:00:00');

-- 3. 迁移基础 12 条商品：全部归属 seller_demo，按原 category 字符串映射到 category_id
UPDATE product p
LEFT JOIN category c ON c.name = p.category
SET p.seller_id   = (SELECT id FROM `user` WHERE username = 'seller_demo'),
    p.category_id = c.id
WHERE p.seller_id IS NULL OR p.category_id IS NULL OR p.category_id = 0;

-- 4. 补齐非空约束与外键（在填充数据后执行，幂等判断避免重复报错）
ALTER TABLE product MODIFY COLUMN seller_id BIGINT NOT NULL COMMENT '卖家用户 ID';
ALTER TABLE product MODIFY COLUMN category_id BIGINT NOT NULL COMMENT '分类 ID';

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
     WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = 'product'
       AND CONSTRAINT_NAME = 'fk_product_seller') = 0,
    'ALTER TABLE product ADD CONSTRAINT fk_product_seller FOREIGN KEY (seller_id) REFERENCES `user` (id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
     WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = 'product'
       AND CONSTRAINT_NAME = 'fk_product_category') = 0,
    'ALTER TABLE product ADD CONSTRAINT fk_product_category FOREIGN KEY (category_id) REFERENCES category (id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
     WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = 'trade_order'
       AND CONSTRAINT_NAME = 'fk_order_product') = 0,
    'ALTER TABLE trade_order ADD CONSTRAINT fk_order_product FOREIGN KEY (product_id) REFERENCES product (id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
     WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = 'trade_order'
       AND CONSTRAINT_NAME = 'fk_order_buyer') = 0,
    'ALTER TABLE trade_order ADD CONSTRAINT fk_order_buyer FOREIGN KEY (buyer_id) REFERENCES `user` (id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
     WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = 'trade_order'
       AND CONSTRAINT_NAME = 'fk_order_seller') = 0,
    'ALTER TABLE trade_order ADD CONSTRAINT fk_order_seller FOREIGN KEY (seller_id) REFERENCES `user` (id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 5. 两条演示订单：待确认 1 条、已完成 1 条；price_snapshot 取下单时商品价格
INSERT INTO trade_order (product_id, buyer_id, seller_id, price_snapshot, status, remark, created_at, updated_at)
SELECT p.id, u.id, p.seller_id, p.price, '待确认', '周末在宿舍楼下当面交易', '2026-09-29 10:00:00', '2026-09-29 10:00:00'
FROM product p
CROSS JOIN `user` u
WHERE p.title = '降噪蓝牙耳机' AND u.username = 'buyer_demo' AND p.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM trade_order o WHERE o.product_id = p.id AND o.status = '待确认');

INSERT INTO trade_order (product_id, buyer_id, seller_id, price_snapshot, status, remark, created_at, updated_at)
SELECT p.id, u.id, p.seller_id, p.price, '已完成', '已当面交付教材', '2026-09-30 15:30:00', '2026-10-01 09:00:00'
FROM product p
CROSS JOIN `user` u
WHERE p.title = '高等数学（第七版）' AND u.username = 'buyer_demo' AND p.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM trade_order o WHERE o.product_id = p.id AND o.status = '已完成');

-- 6. 订单与商品状态联动：待确认/已确认 → 已锁定，已完成 → 已售出
UPDATE product p
JOIN trade_order o ON o.product_id = p.id AND o.status IN ('待确认', '已确认')
SET p.status = '已锁定'
WHERE p.status <> '已售出';

UPDATE product p
JOIN trade_order o ON o.product_id = p.id AND o.status = '已完成'
SET p.status = '已售出';

-- 7. 基线核对（可选执行查看）
-- SELECT status, COUNT(*) FROM product WHERE deleted = 0 GROUP BY status;
-- SELECT id, product_id, buyer_id, seller_id, price_snapshot, status FROM trade_order;
