-- =====================================================================
-- V15: 单校默认模式配置（萍乡学院）
-- 适用版本：v2.1+
-- 说明：
--   1. 默认关闭多校选择（mk.school.multi_enabled=0），冷启动直达默认学校、
--      微信登录自动绑定/统一切回默认学校，收起小程序切校入口。
--   2. 日后扩大到多校时，在管理后台将 mk.school.multi_enabled 改为 1，
--      无需发版即可自动恢复选校页与切换入口。
-- =====================================================================

INSERT IGNORE INTO `ct_config` (`config_key`, `config_value`, `value_type`, `remark`) VALUES
('mk.school.multi_enabled', '0',        'BOOL',   '是否开启多校选择：0=单校默认模式，1=开放选校页'),
('mk.school.default_name',  '萍乡学院', 'STRING', '单校模式默认学校全称（对应 ct_school.name）');
