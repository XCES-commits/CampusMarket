-- 校园二手交易平台 · 基础阶段初始化脚本
-- 对应笔记：开发环境与基础 3.1/3.2、商品管理 2.1/8.4
-- 只重建本地教学使用的 product 表；进阶阶段迁移见 migrate_v2.sql（由 A 维护）
-- 验收基线：12 条（在售 11、已下架 1）；keyword=耳机 得 1 条；category=数码 得 4 条

CREATE DATABASE IF NOT EXISTS campus_market DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE campus_market;

DROP TABLE IF EXISTS product;

CREATE TABLE product (
    id              BIGINT          NOT NULL AUTO_INCREMENT COMMENT '主键',
    title           VARCHAR(100)    NOT NULL COMMENT '商品名称',
    category        VARCHAR(50)     NOT NULL COMMENT '分类（基础阶段为字符串）',
    price           DECIMAL(10, 2)  NOT NULL COMMENT '价格',
    condition_label VARCHAR(20)     NOT NULL COMMENT '成色',
    description     VARCHAR(500)    DEFAULT NULL COMMENT '描述',
    status          VARCHAR(10)     NOT NULL DEFAULT '在售' COMMENT '状态：在售/已下架',
    created_at      DATETIME        DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at      DATETIME        DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted         TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常，1 已删除',
    PRIMARY KEY (id),
    INDEX idx_category (category),
    INDEX idx_status (status),
    INDEX idx_created_at (created_at),
    CONSTRAINT chk_price_positive CHECK (price > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='商品表（基础阶段）';

INSERT INTO product (title, category, price, condition_label, description, status, created_at, updated_at) VALUES
('降噪蓝牙耳机',       '数码',     199.00, '九成新', '主动降噪，续航约 20 小时，附原装充电线与收纳盒，宿舍自用出售。',       '在售',   '2026-09-02 10:15:00', '2026-09-02 10:15:00'),
('机械键盘 87 键',     '数码',     129.00, '八成新', '红轴手感，键帽无打油，支持三模连接，适合编程与游戏。',               '在售',   '2026-09-05 14:20:00', '2026-09-05 14:20:00'),
('iPad 9 代 64G',      '数码',    1350.00, '九成新', '银色 Wi-Fi 版，带保护壳与钢化膜，电池健康良好，无磕碰。',            '在售',   '2026-09-08 09:30:00', '2026-09-08 09:30:00'),
('Wacom 数位板 CTL-4100', '数码',  260.00, '八成新', '绘画课使用，压感正常，附笔与备用笔尖，因升级设备暂不出售。',        '已下架', '2026-09-10 16:40:00', '2026-09-20 11:00:00'),
('高等数学（第七版）', '图书',      25.00, '九成新', '上册，书页干净无涂画，适合大一新生预习或复习。',                     '在售',   '2026-09-12 08:50:00', '2026-09-12 08:50:00'),
('Java 核心技术卷 I',  '图书',      38.00, '八成新', '基础篇，少量铅笔标注，配套源码可一并赠送。',                         '在售',   '2026-09-14 19:05:00', '2026-09-14 19:05:00'),
('考研英语真题汇编',   '图书',      32.00, '七成新', '近十年真题，含解析册，适合备考同学。',                               '在售',   '2026-09-16 13:10:00', '2026-09-16 13:10:00'),
('大学英语四级词汇',   '图书',      18.00, '九成新', '便携版，封面轻微磨损，内页整洁。',                                   '在售',   '2026-09-18 20:25:00', '2026-09-18 20:25:00'),
('折叠收纳箱 3 个',    '生活用品',  35.00, '九成新', '可叠放，适合宿舍整理衣物与书本，搬家清仓。',                         '在售',   '2026-09-21 11:35:00', '2026-09-21 11:35:00'),
('不锈钢保温杯',       '生活用品',  28.00, '全新',   '500ml，未拆封，校园活动奖品多余转出。',                               '在售',   '2026-09-23 15:45:00', '2026-09-23 15:45:00'),
('宿舍护眼小台灯',     '生活用品',  22.00, '八成新', '三档调光，USB 供电，灯臂可调节，功能完好。',                         '在售',   '2026-09-25 17:20:00', '2026-09-25 17:20:00'),
('篮球（斯伯丁）',     '运动户外',  85.00, '八成新', '室外场地使用过，气足纹路清晰，附打气筒。',                           '在售',   '2026-09-28 18:00:00', '2026-09-28 18:00:00');
