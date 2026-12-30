SET NAMES utf8mb4;

-- 发布内容机审后台可配（v1.8）：内置词表仍是代码里的硬底线，后台只能追加词与整体停用。
-- 幂等：ON DUPLICATE KEY UPDATE 只刷类型与说明，不覆盖运营已改过的值。
INSERT INTO `ct_config` (`config_key`, `config_value`, `value_type`, `remark`) VALUES
('mk.product.sensitive.enabled', '1', 'BOOL',   '发布机审总开关（1 开启 / 0 停用）；停用后内置词表与追加词均不扫描'),
('mk.product.sensitive.words',   '',  'STRING', '后台追加敏感词，逗号/顿号/分号/换行分隔；少于 2 字的词自动忽略')
ON DUPLICATE KEY UPDATE
  `value_type` = VALUES(`value_type`),
  `remark`     = VALUES(`remark`);
