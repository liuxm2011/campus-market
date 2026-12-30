-- 萍乡学院演示数据：新增「帮美女室友找对象」服务商品（幂等，可重跑）
-- 合规口径：室友本人知情并同意；只做信息转达，由其本人决定是否交换微信
SET NAMES utf8mb4;

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88506, 688, 9000102, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='服务'),
  '帮美女室友找对象',
  '室友单身，性格好、爱运动，想帮她找个同校靠谱对象。她本人知情并同意发这条。有意向先加我聊基本情况，我把你的信息转给她，她愿意再交换微信。不接受海投、代聊和骚扰，事成请我喝杯奶茶就行。',
  5.00, NULL, 1, '/mk/upload/2026/11/17/px_intro_20261117.jpg', 1, 0, '线上聊 / 校园内面聊',
  'px_jieshao', 0, 28, 2, NOW() - INTERVAL 1 HOUR, NOW() - INTERVAL 1 HOUR, NOW() - INTERVAL 1 HOUR
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88506);

-- 已存在时同步为最新文案（幂等）
UPDATE `ct_product`
   SET `title` = '帮美女室友找对象',
       `description` = '室友单身，性格好、爱运动，想帮她找个同校靠谱对象。她本人知情并同意发这条。有意向先加我聊基本情况，我把你的信息转给她，她愿意再交换微信。不接受海投、代聊和骚扰，事成请我喝杯奶茶就行。',
       `meet_place` = '线上聊 / 校园内面聊'
 WHERE `id` = 88506;

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88506, '/mk/upload/2026/11/17/px_intro_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88506 AND `sort`=0);
