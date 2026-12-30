SET NAMES utf8mb4;

-- 联系方式查看限流改双维度（v1.9）：
--   - 全局每日总额：商品 20 → 200、求购 10 → 200（防刷靠单联系人维度，总额放宽不伤正常使用）
--   - 新增单联系人维度：同一卖家/求购发布者每天最多 100 次
-- 幂等：UPDATE 直接覆盖目标值（产品明确要放宽）；新键用 INSERT ... ON DUPLICATE KEY UPDATE 只刷类型与说明。

UPDATE `ct_config` SET `config_value` = '200', `remark` = '单用户每日查看商品联系方式上限（次），全局总额度' 
  WHERE `config_key` = 'mk.product.contact.daily.limit';
UPDATE `ct_config` SET `config_value` = '200', `remark` = '单用户每日查看求购联系方式上限（次），全局总额度' 
  WHERE `config_key` = 'mk.wanted.contact.daily.limit';

INSERT INTO `ct_config` (`config_key`, `config_value`, `value_type`, `remark`) VALUES
('mk.product.contact.per.seller.daily.limit',   '100', 'INT', '单用户每日查看同一卖家联系方式上限（次）'),
('mk.wanted.contact.per.publisher.daily.limit', '100', 'INT', '单用户每日查看同一求购发布者联系方式上限（次）')
ON DUPLICATE KEY UPDATE
  `value_type` = VALUES(`value_type`),
  `remark`     = VALUES(`remark`);
