-- =====================================================================
-- V14: 纯信息撮合 V1 放宽发布价格与求购预算约束（允许面议）
-- 适用版本：campus-market >= v1.10（MySQL 8.0+）
-- 执行说明：由 Flyway 自动执行；不删表、不丢数据，仅放宽 CHECK 与可空约束
--   1. ct_product.price 允许为 0（0 表示面议）
--   2. ct_wanted.budget_max 允许为 NULL（budget_min 与 budget_max 同为 NULL 表示面议）
-- =====================================================================

ALTER TABLE `ct_product`
    DROP CHECK `chk_product_price`,
    ADD CONSTRAINT `chk_product_price` CHECK (`price` >= 0);

ALTER TABLE `ct_wanted`
    DROP CHECK `chk_wanted_budget`,
    MODIFY COLUMN `budget_max` DECIMAL(10,2) NULL DEFAULT NULL COMMENT '预算上限，可空（空表示面议）',
    ADD CONSTRAINT `chk_wanted_budget` CHECK (
        (`budget_max` IS NULL AND `budget_min` IS NULL)
        OR (`budget_max` IS NOT NULL AND `budget_max` > 0 AND (`budget_min` IS NULL OR `budget_max` >= `budget_min`))
    );
