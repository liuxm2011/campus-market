SET NAMES utf8mb4;

-- v1.5 私密留言：买家在商品详情页给卖家留言，仅双方可见。
-- 复用 ct_message，新增 from_user_id（0=平台系统消息，>0=用户对用户），
-- biz_type=PRODUCT_MESSAGE + biz_id=商品ID 聚合同一商品下的双方往来。
ALTER TABLE `ct_message`
  ADD COLUMN `from_user_id` BIGINT UNSIGNED NOT NULL DEFAULT 0
    COMMENT '发送人 ID，0=平台系统消息' AFTER `user_id`;

-- 私密留言按「商品」聚合查询（user_id = me OR from_user_id = me），
-- 走该索引避免全表扫描。
ALTER TABLE `ct_message`
  ADD KEY `idx_biz_type_time` (`biz_type`, `biz_id`, `create_time`);
