-- =====================================================================
-- Flyway V9：纯信息撮合改造 · 删除交易域
--
-- 背景：平台改为「只撮合、不经手资金」，订单 / 支付 / 退款 / 结算 / 钱包整体下线。
-- 说明：
--   · 全部语句幂等：可重复执行，第二次执行影响 0 行；
--   · 先回填历史「交易中」商品，再删表，避免状态悬空；
--   · ct_contact_view 保留（求购复用），仅清理历史 ORDER 留痕；
--   · ct_message 历史消息保留（点击时 targetPath 返回 null，不跳转）；
--   · 历史订单等数据按产品决策彻底删除，删表前请先做好数据库备份。
-- =====================================================================

SET NAMES utf8mb4;

-- 1. 商品状态回填：交易中(2) → 已下架(1)，卖家可重新上架
UPDATE ct_product SET status = 1 WHERE status = 2;

-- 2. 联系方式留痕：仅保留求购（WANTED），清理订单（ORDER）历史
DELETE FROM ct_contact_view WHERE biz_type = 'ORDER';

-- 3. 下线交易相关系统参数（费用/订单/退款/结算/支付）
DELETE FROM ct_config
WHERE config_key LIKE 'mk.fee.%'
   OR config_key LIKE 'mk.order.%'
   OR config_key LIKE 'mk.refund.%'
   OR config_key LIKE 'mk.settle.%'
   OR config_key LIKE 'mk.pay.%';

-- 4. 角色权限去掉订单/退款/结算码（重复执行时 WHERE 不再命中）
UPDATE ct_role
SET perm_json = JSON_ARRAY('dashboard:view', 'product:*', 'wanted:*')
WHERE code = 'SCHOOL_ADMIN'
  AND JSON_CONTAINS(perm_json, JSON_QUOTE('order:view'));

UPDATE ct_role
SET perm_json = JSON_ARRAY('dashboard:view', 'product:view', 'message:send')
WHERE code = 'CS'
  AND JSON_CONTAINS(perm_json, JSON_QUOTE('order:view'));

UPDATE ct_role
SET perm_json = JSON_ARRAY('dashboard:view', 'report:view')
WHERE code = 'FINANCE'
  AND JSON_CONTAINS(perm_json, JSON_QUOTE('settlement:*'));

-- 5. 删除交易域表（子表先删；本库无跨表外键，顺序仅保证可读性）
DROP TABLE IF EXISTS ct_order_proof;
DROP TABLE IF EXISTS ct_payment;
DROP TABLE IF EXISTS ct_refund;
DROP TABLE IF EXISTS ct_settlement;
DROP TABLE IF EXISTS ct_order_log;
DROP TABLE IF EXISTS ct_user_wallet;
DROP TABLE IF EXISTS ct_order;
