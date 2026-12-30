SET NAMES utf8mb4;

-- v1.7 发布联系方式自动带（方案A）：ct_user 存用户级微信/QQ 联系方式，
-- 发布/编辑商品时 contact 缺项自动从资料兜底，并把新值写回资料中心。
ALTER TABLE `ct_user`
  ADD COLUMN `wechat` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '微信号（资料中心，发布商品自动带入）' AFTER `phone_tail`,
  ADD COLUMN `qq` VARCHAR(32) NOT NULL DEFAULT '' COMMENT 'QQ 号（资料中心，发布商品自动带入）' AFTER `wechat`;
