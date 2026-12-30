-- =====================================================================
-- campus-market · 约束验证脚本
-- 用法：mysql --force --unbuffered < verify_constraint.sql
--       必须带 --force（遇错继续）；--unbuffered 让结果逐条刷出。
-- 说明：每条「应报错」的语句都必须返回 ERROR 才能算通过（CHECK 3819 / 唯一键 1062）
--       脚本末尾自行清理测试数据，不污染业务表
--       纯信息撮合改造后仅保留商品/求购/用户三类约束用例
-- =====================================================================

SET NAMES utf8mb4;

-- 0. 清理上次可能残留
DELETE FROM ct_product WHERE title     LIKE 'VC-%';
DELETE FROM ct_user    WHERE openid    LIKE 'vc_%';

-- 1. 准备基础数据
INSERT INTO ct_user (openid, nickname, phone_hash, phone_tail)
VALUES ('vc_seller', '验证卖家', REPEAT('c', 64), '0002');

SET @seller = (SELECT id FROM ct_user WHERE openid = 'vc_seller');
SET @buyer  = @seller;

-- 2. 用例 1：售价 0，应报 ERROR 3819（chk_product_price）
INSERT INTO ct_product (school_id, seller_id, category_id, title, price, rank_time)
VALUES (1, @seller, 1, 'VC-零元商品', 0, NOW());

-- 3. 用例 2：求购预算倒挂（500 < 100），应报 ERROR 3819
INSERT INTO ct_wanted (school_id, user_id, category_id, title, budget_min, budget_max, expire_time)
VALUES (1, @buyer, 1, 'VC-求购', 500.00, 100.00, NOW() + INTERVAL 15 DAY);

-- 4. 用例 3：手机号 hash 重复注册，应报 ERROR 1062（uk_phone_hash）
INSERT INTO ct_user (openid, nickname, phone_hash, phone_tail)
VALUES ('vc_seller2', '验证卖家2', REPEAT('c', 64), '0002');

-- 清理
DELETE FROM ct_product WHERE title     LIKE 'VC-%';
DELETE FROM ct_user    WHERE openid    LIKE 'vc_%';

SELECT '--- 清理后行数（测试数据应为 0）---' AS step;
SELECT (SELECT COUNT(*) FROM ct_product WHERE title LIKE 'VC-%') AS vc_products,
       (SELECT COUNT(*) FROM ct_user WHERE openid LIKE 'vc_%')   AS vc_users;
