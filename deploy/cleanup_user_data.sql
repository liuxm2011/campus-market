-- =====================================================================
-- 校园集市 · 清理全部用户数据（重新测试用）
--
-- 用法：在 Navicat / DataGrip / mysql 客户端连上服务器数据库 campus_market 后，
--       整体复制本文件内容执行。
--
-- 清理范围（全删）：
--   ct_user 及其所有关联业务数据：商品/图片/分享/消息/收藏/求购/订阅/预警日志/
--   额度/AI 日志/联系方式留痕
--   （订单/支付/退款/结算等 7 张交易表已由 Flyway V9 删除，本脚本不再涉及）
--
-- 保留（不动）：ct_school、ct_category、ct_config、ct_role、ct_admin、
--   ct_admin_log、flyway_schema_history（迁移历史，勿删）
--
-- ⚠️ 不可逆操作，执行前请确认！
-- =====================================================================

-- 关掉外键检查（表间无 FK 但保险起见）
SET FOREIGN_KEY_CHECKS = 0;

-- ---- 先删所有「子/关联」表（按依赖顺序） ----
DELETE FROM `ct_product_image`;   -- 商品图片
DELETE FROM `ct_product_share`;   -- 商品分享
DELETE FROM `ct_ai_log`;          -- AI 调用日志
DELETE FROM `ct_alert_log`;       -- 订阅预警日志
DELETE FROM `ct_favorite`;        -- 收藏
DELETE FROM `ct_subscription`;    -- 订阅
DELETE FROM `ct_wanted`;          -- 求购
DELETE FROM `ct_message`;         -- 站内消息
DELETE FROM `ct_wx_quota`;        -- 微信额度
DELETE FROM `ct_contact_view`;    -- 联系方式查看留痕
DELETE FROM `ct_product`;         -- 商品

-- ---- 最后删用户主表 ----
DELETE FROM `ct_user`;

-- ---- 重置自增 ID，让新测试数据从 1 开始 ----
ALTER TABLE `ct_user`          AUTO_INCREMENT = 1;
ALTER TABLE `ct_product`       AUTO_INCREMENT = 1;
ALTER TABLE `ct_product_image` AUTO_INCREMENT = 1;
ALTER TABLE `ct_product_share` AUTO_INCREMENT = 1;
ALTER TABLE `ct_contact_view`  AUTO_INCREMENT = 1;
ALTER TABLE `ct_message`       AUTO_INCREMENT = 1;
ALTER TABLE `ct_favorite`      AUTO_INCREMENT = 1;
ALTER TABLE `ct_wanted`        AUTO_INCREMENT = 1;
ALTER TABLE `ct_subscription`  AUTO_INCREMENT = 1;
ALTER TABLE `ct_alert_log`     AUTO_INCREMENT = 1;
ALTER TABLE `ct_wx_quota`      AUTO_INCREMENT = 1;
ALTER TABLE `ct_ai_log`        AUTO_INCREMENT = 1;

SET FOREIGN_KEY_CHECKS = 1;

-- ---- 自检（期望全部为 0） ----
SELECT 'ct_user' AS t, COUNT(*) AS cnt FROM `ct_user`
UNION ALL SELECT 'ct_product', COUNT(*) FROM `ct_product`
UNION ALL SELECT 'ct_wanted', COUNT(*) FROM `ct_wanted`
UNION ALL SELECT 'ct_message', COUNT(*) FROM `ct_message`;
