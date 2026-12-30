-- =====================================================================
-- 萍乡学院演示数据（2026-11-17）
-- 用途：给萍乡学院（school_id=688）造「求购 + 服务商品 + 二手商品」演示数据，
--       同时完成分类体系调整（新增 服务/跑腿/宿舍好物，停用旧分类并迁移存量）。
-- 幂等：全部 INSERT ... SELECT WHERE NOT EXISTS，可重复执行；分类用 INSERT IGNORE。
-- 铁律：必须 --default-character-set=utf8mb4
-- =====================================================================

SET NAMES utf8mb4;

-- =====================================================================
-- 一、分类体系调整
-- =====================================================================

-- 1. 新增分类（幂等；icon 语义标识，前端映射图标）
INSERT IGNORE INTO `ct_category` (`parent_id`, `name`, `icon`, `sort`, `status`) VALUES
(0, '服务',   'service', 10, 0),
(0, '跑腿',   'run',     20, 0),
(0, '宿舍好物', 'dorm',   70, 0);

-- 2. 调整保留分类 sort（数码 30 / 图书 40 / 生活 50 / 美妆 60 / 其他 80）
UPDATE `ct_category` SET `sort` = 30 WHERE `parent_id` = 0 AND `name` = '数码';
UPDATE `ct_category` SET `sort` = 40 WHERE `parent_id` = 0 AND `name` = '图书';
UPDATE `ct_category` SET `sort` = 50 WHERE `parent_id` = 0 AND `name` = '生活';
UPDATE `ct_category` SET `sort` = 60 WHERE `parent_id` = 0 AND `name` = '美妆';
UPDATE `ct_category` SET `sort` = 80 WHERE `parent_id` = 0 AND `name` = '其他';

-- 3. 停用旧分类（教材/考研→图书，服饰/运动/乐器/冒烟→其他）
UPDATE `ct_category` SET `status` = 1
 WHERE `parent_id` = 0 AND `name` IN ('教材', '考研', '服饰', '运动', '乐器', '冒烟分类');

-- 4. 存量商品/求购分类迁移（按分类名动态映射，勿硬编码 id）
UPDATE `ct_product` SET `category_id` = (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='图书')
 WHERE `category_id` IN (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name` IN ('教材','考研'));
UPDATE `ct_product` SET `category_id` = (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='其他')
 WHERE `category_id` IN (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name` IN ('服饰','运动','乐器','冒烟分类'));

UPDATE `ct_wanted` SET `category_id` = (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='图书')
 WHERE `category_id` IN (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name` IN ('教材','考研'));
UPDATE `ct_wanted` SET `category_id` = (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='其他')
 WHERE `category_id` IN (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name` IN ('服饰','运动','乐器','冒烟分类'));

-- =====================================================================
-- 二、萍乡学院假用户（挂 school_id=688）
--    手机号留空（未绑号，SQL 直插不经过发布校验，仅演示展示用）
-- =====================================================================

INSERT INTO `ct_user` (`id`, `openid`, `unionid`, `nickname`, `avatar`, `school_id`, `status`,
                       `alert_enabled`, `agreement_version`, `agreement_time`, `last_login_time`,
                       `create_time`, `update_time`)
SELECT 9000101, 'mock_px_001', NULL, '小陈同学', '', 688, 0, 1, 'v1.0', NOW(), NOW(), NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM `ct_user` WHERE `id` = 9000101);

INSERT INTO `ct_user` (`id`, `openid`, `unionid`, `nickname`, `avatar`, `school_id`, `status`,
                       `alert_enabled`, `agreement_version`, `agreement_time`, `last_login_time`,
                       `create_time`, `update_time`)
SELECT 9000102, 'mock_px_002', NULL, '萍乡阿俊', '', 688, 0, 1, 'v1.0', NOW(), NOW(), NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM `ct_user` WHERE `id` = 9000102);

INSERT INTO `ct_user` (`id`, `openid`, `unionid`, `nickname`, `avatar`, `school_id`, `status`,
                       `alert_enabled`, `agreement_version`, `agreement_time`, `last_login_time`,
                       `create_time`, `update_time`)
SELECT 9000103, 'mock_px_003', NULL, '宿舍楼长', '', 688, 0, 1, 'v1.0', NOW(), NOW(), NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM `ct_user` WHERE `id` = 9000103);

INSERT INTO `ct_user` (`id`, `openid`, `unionid`, `nickname`, `avatar`, `school_id`, `status`,
                       `alert_enabled`, `agreement_version`, `agreement_time`, `last_login_time`,
                       `create_time`, `update_time`)
SELECT 9000104, 'mock_px_004', NULL, '计算机小王', '', 688, 0, 1, 'v1.0', NOW(), NOW(), NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM `ct_user` WHERE `id` = 9000104);

INSERT INTO `ct_user` (`id`, `openid`, `unionid`, `nickname`, `avatar`, `school_id`, `status`,
                       `alert_enabled`, `agreement_version`, `agreement_time`, `last_login_time`,
                       `create_time`, `update_time`)
SELECT 9000105, 'mock_px_005', NULL, '热心学姐', '', 688, 0, 1, 'v1.0', NOW(), NOW(), NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM `ct_user` WHERE `id` = 9000105);

-- =====================================================================
-- 三、求购（带饭 / 代课 / 给闺蜜找对象 / 捞人 / 家教，挂萍乡学院用户）
-- =====================================================================

-- 求带饭（跑腿）
INSERT INTO `ct_wanted`
  (`id`, `school_id`, `user_id`, `category_id`, `title`, `budget_min`, `budget_max`,
   `cond_level`, `delivery_type`, `description`, `contact_wechat`, `status`, `expire_time`,
   `view_count`, `contact_count`, `create_time`)
SELECT 100, 688, 9000101, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='跑腿'),
  '求带饭 中午不想下楼', 8.00, 15.00, NULL, 0,
  '天气太冷不想下楼，求同学中午帮忙带一份饭到宿舍楼下。饭钱我出，跑腿费可加。食堂三楼麻辣香锅优先。',
  'px_daifan', 0, DATE_ADD(NOW(), INTERVAL 15 DAY), 12, 0, DATE_SUB(NOW(), INTERVAL 3 HOUR)
WHERE NOT EXISTS (SELECT 1 FROM `ct_wanted` WHERE `id` = 100);

-- 求代课（服务）
INSERT INTO `ct_wanted`
  (`id`, `school_id`, `user_id`, `category_id`, `title`, `budget_min`, `budget_max`,
   `cond_level`, `delivery_type`, `description`, `contact_wechat`, `status`, `expire_time`,
   `view_count`, `contact_count`, `create_time`)
SELECT 101, 688, 9000102, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='服务'),
  '求代课 明天上午一二节', 30.00, 50.00, NULL, 0,
  '明天上午第一二节有急事请假，求同学帮忙代一节课。教室在英华楼 302，只需要签到+答到，不点名提问。',
  'px_daike', 0, DATE_ADD(NOW(), INTERVAL 15 DAY), 9, 0, DATE_SUB(NOW(), INTERVAL 1 DAY)
WHERE NOT EXISTS (SELECT 1 FROM `ct_wanted` WHERE `id` = 101);

-- 给闺蜜找对象（服务）
INSERT INTO `ct_wanted`
  (`id`, `school_id`, `user_id`, `category_id`, `title`, `budget_min`, `budget_max`,
   `cond_level`, `delivery_type`, `description`, `contact_wechat`, `status`, `expire_time`,
   `view_count`, `contact_count`, `create_time`)
SELECT 102, 688, 9000103, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='服务'),
  '给闺蜜找对象 性格超好', 0.00, 99.00, NULL, 0,
  '闺蜜 22 岁，萍乡学院在读，性格开朗爱笑，喜欢看电影和爬山。想认识靠谱的男生，有意向的可以加我细聊，帮你牵线！',
  'px_meizhi', 0, DATE_ADD(NOW(), INTERVAL 15 DAY), 45, 0, DATE_SUB(NOW(), INTERVAL 2 DAY)
WHERE NOT EXISTS (SELECT 1 FROM `ct_wanted` WHERE `id` = 102);

-- 捞人（服务）
INSERT INTO `ct_wanted`
  (`id`, `school_id`, `user_id`, `category_id`, `title`, `budget_min`, `budget_max`,
   `cond_level`, `delivery_type`, `description`, `contact_wechat`, `status`, `expire_time`,
   `view_count`, `contact_count`, `create_time`)
SELECT 103, 688, 9000104, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='服务'),
  '捞人 昨天图书馆三楼白T男生', 0.00, 10.00, NULL, 0,
  '昨天下午在图书馆三楼靠窗位置，穿白色卫衣背黑色书包的男生，有点清瘦。当时没敢搭话，有认识的同学帮忙捞一下，奶茶相谢！',
  'px_laoren', 0, DATE_ADD(NOW(), INTERVAL 15 DAY), 60, 0, DATE_SUB(NOW(), INTERVAL 5 HOUR)
WHERE NOT EXISTS (SELECT 1 FROM `ct_wanted` WHERE `id` = 103);

-- 求家教（服务）
INSERT INTO `ct_wanted`
  (`id`, `school_id`, `user_id`, `category_id`, `title`, `budget_min`, `budget_max`,
   `cond_level`, `delivery_type`, `description`, `contact_wechat`, `status`, `expire_time`,
   `view_count`, `contact_count`, `create_time`)
SELECT 104, 688, 9000105, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='服务'),
  '求家教 辅导高等数学', 50.00, 100.00, NULL, 0,
  '大一高数挂科了，想找同学周末辅导，一次两小时。讲得清楚的优先，价格可谈，长期辅导可优惠。',
  'px_jiajiao', 0, DATE_ADD(NOW(), INTERVAL 15 DAY), 18, 0, DATE_SUB(NOW(), INTERVAL 8 HOUR)
WHERE NOT EXISTS (SELECT 1 FROM `ct_wanted` WHERE `id` = 104);

-- =====================================================================
-- 四、服务商品（带饭 / 拿快递 / 代做PPT / 视频剪辑 / 代跑校园跑）
--    图片复用服务器真实原图（/mk/upload/2026/10/26/ 批次，2026-10-26 上传）
-- =====================================================================

-- 帮带饭（跑腿）
INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88501, 688, 9000101, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='跑腿'),
  '帮带饭 一食堂/二食堂都行',
  '同学你好，我在一食堂附近住，可以帮带饭。一单 5 元，饭钱你转我。午饭/晚饭高峰期都接单，加微信发菜单，送到宿舍楼下。',
  5.00, NULL, 2, '/mk/upload/2026/11/17/px_meal_20261117.jpg', 1, 0, '一食堂门口 / 宿舍楼下',
  'px_bangdai', 0, 32, 3, NOW() - INTERVAL 2 HOUR, NOW() - INTERVAL 2 HOUR, NOW() - INTERVAL 2 HOUR
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88501);

-- 代取快递（跑腿）
INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88502, 688, 9000102, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='跑腿'),
  '代取快递 菜鸟驿站',
  '顺路帮取快递，小件 3 元，大件/重物 5 元起。发取件码给我，取完放宿舍楼下或约地点面交。每天下午下课一趟。',
  3.00, NULL, 2, '/mk/upload/2026/11/17/px_parcel_20261117.jpg', 1, 0, '菜鸟驿站 / 宿舍楼下',
  'px_kuaidi', 0, 24, 2, NOW() - INTERVAL 4 HOUR, NOW() - INTERVAL 4 HOUR, NOW() - INTERVAL 4 HOUR
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88502);

-- 代做 PPT（服务）
INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88503, 688, 9000103, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='服务'),
  '代做PPT 课件/汇报/竞赛',
  '擅长做 PPT，课件汇报、课程展示、竞赛路演都可以。基础版 50 元（5-10 页），精修版 80 元起，含模板美化+排版，24h 内交付。',
  50.00, NULL, 1, '/mk/upload/2026/11/17/px_ppt_20261117.jpg', 1, 0, '线上交付 / 约面交',
  'px_ppt', 0, 41, 5, NOW() - INTERVAL 6 HOUR, NOW() - INTERVAL 6 HOUR, NOW() - INTERVAL 6 HOUR
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88503);

-- 找人视频剪辑（服务）
INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88504, 688, 9000104, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='服务'),
  '视频剪辑 活动/社团/个人 Vlog',
  '会剪映和 PR，接社团活动视频、个人 Vlog 剪辑。短视频 30 元/条，长视频 80 元起，可配字幕音乐转场。发素材给需求即可。',
  80.00, NULL, 1, '/mk/upload/2026/11/17/px_video_20261117.jpg', 1, 0, '线上交付 / 约面交',
  'px_edit', 0, 19, 2, NOW() - INTERVAL 1 DAY, NOW() - INTERVAL 1 DAY, NOW() - INTERVAL 1 DAY
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88504);

-- 代跑校园跑（服务·擦边，演示数据，正式上线不建议）
INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88505, 688, 9000105, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='服务'),
  '代跑校园跑 每天打卡',
  '晨跑/日常跑步打卡可以帮忙，一次 5 元，包周包月优惠。按时段跑，可指定路线。加微信详聊，诚信接单。',
  5.00, NULL, 1, '/mk/upload/2026/11/17/px_run_20261117.jpg', 1, 0, '运动场 / 指定路线',
  'px_paobu', 0, 55, 7, NOW() - INTERVAL 3 HOUR, NOW() - INTERVAL 3 HOUR, NOW() - INTERVAL 3 HOUR
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88505);

-- 帮美女室友找对象（服务·合规：室友知情同意，只转达信息）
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

-- 商品图片（每件 1 张，与 cover_url 一致；幂等：按 product_id+sort 去重）
INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88501, '/mk/upload/2026/11/17/px_meal_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88501 AND `sort`=0);
INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88502, '/mk/upload/2026/11/17/px_parcel_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88502 AND `sort`=0);
INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88503, '/mk/upload/2026/11/17/px_ppt_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88503 AND `sort`=0);
INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88504, '/mk/upload/2026/11/17/px_video_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88504 AND `sort`=0);
INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88505, '/mk/upload/2026/11/17/px_run_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88505 AND `sort`=0);
INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88506, '/mk/upload/2026/11/17/px_intro_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88506 AND `sort`=0);

-- =====================================================================
-- 五、二手商品（数码 / 图书 / 生活 / 美妆 / 宿舍好物 / 其他 各 1 件）
-- =====================================================================
-- 二手·数码：蓝牙耳机
INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88511, 688, 9000101, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='数码'),
  '无线蓝牙耳机 九成新',
  '用了不到半年，音质不错，续航正常，充电仓无划痕。耳机戴久了耳朵疼，所以出。可当面试听验货。',
  45.00, 129.00, 2, '/mk/upload/2026/11/17/px_earbuds_20261117.jpg', 1, 0, '南门快递驿站旁',
  'px_erji', 0, 21, 2, NOW() - INTERVAL 1 DAY, NOW() - INTERVAL 1 DAY, NOW() - INTERVAL 1 DAY
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88511);

-- 二手·图书：四级真题
INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88512, 688, 9000102, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='图书'),
  '英语四级真题 2025版',
  '2025 年 6 月那场真题，只写了听力和阅读部分，作文页全新。附赠词汇手册和答题卡。图书馆南门自提。',
  15.00, 49.80, 3, '/mk/upload/2026/11/17/px_book_20261117.jpg', 1, 1, '图书馆南门自提点',
  'px_siji', 0, 13, 1, NOW() - INTERVAL 2 DAY, NOW() - INTERVAL 2 DAY, NOW() - INTERVAL 2 DAY
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88512);

-- 二手·生活：台灯
INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88513, 688, 9000103, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='生活'),
  '宿舍台灯 护眼 LED',
  '毕业清宿舍出，灯臂正常无频闪，三档亮度，USB 供电。面交可现场验灯。',
  25.00, 79.00, 2, '/mk/upload/2026/11/17/px_lamp_20261117.jpg', 1, 0, '一食堂门口',
  'px_taideng', 0, 17, 1, NOW() - INTERVAL 3 DAY, NOW() - INTERVAL 3 DAY, NOW() - INTERVAL 3 DAY
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88513);

-- 二手·美妆：口红
INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88514, 688, 9000104, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='美妆'),
  '口红 全新未拆封',
  '室友帮我多买了一只，色号买错了用不上，全新未拆封，票据齐全。可小刀，校内面交。',
  55.00, 129.00, 1, '/mk/upload/2026/11/17/px_lipstick_20261117.jpg', 1, 0, '二食堂门口',
  'px_kouhong', 0, 9, 0, NOW() - INTERVAL 4 DAY, NOW() - INTERVAL 4 DAY, NOW() - INTERVAL 4 DAY
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88514);

-- 二手·宿舍好物：静音无线键盘
INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88515, 688, 9000105, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='宿舍好物'),
  '宿舍静音无线键盘',
  '宿舍用静音键盘，白色 87 键，键程手感和笔记本接近，USB-C 充电一次用一个月。毕业出，功能正常无磕碰，可现场试打。',
  45.00, 128.00, 2, '/mk/upload/2026/11/17/px_keyboard_20261117.jpg', 1, 0, '28 号楼楼下',
  'px_shouna', 0, 6, 0, NOW() - INTERVAL 5 DAY, NOW() - INTERVAL 5 DAY, NOW() - INTERVAL 5 DAY
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88515);

-- 二手·其他：白色手表
INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88516, 688, 9000101, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='其他'),
  '白色简约手表 全新',
  '买来没怎么戴，白色表带简约百搭，石英机芯走时准，日常防水。全新带原盒，校内面交可当面验。',
  60.00, 199.00, 1, '/mk/upload/2026/11/17/px_watch_20261117.jpg', 1, 0, '南门快递驿站旁',
  'px_fengshan', 0, 8, 0, NOW() - INTERVAL 6 DAY, NOW() - INTERVAL 6 DAY, NOW() - INTERVAL 6 DAY
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88516);

-- 二手商品图片（幂等：按 product_id+sort 去重）
INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88511, '/mk/upload/2026/11/17/px_earbuds_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88511 AND `sort`=0);
INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88512, '/mk/upload/2026/11/17/px_book_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88512 AND `sort`=0);
INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88513, '/mk/upload/2026/11/17/px_lamp_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88513 AND `sort`=0);
INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88514, '/mk/upload/2026/11/17/px_lipstick_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88514 AND `sort`=0);
INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88515, '/mk/upload/2026/11/17/px_keyboard_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88515 AND `sort`=0);
INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88516, '/mk/upload/2026/11/17/px_watch_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88516 AND `sort`=0);

-- =====================================================================
-- 执行后自检（人工核对）：
--   SELECT id,name,icon,sort,status FROM ct_category ORDER BY sort;      -- 8 启用 + 6 停用
--   SELECT COUNT(*) FROM ct_user WHERE school_id=688;                    -- 8（3 真实 + 5 mock）
--   SELECT COUNT(*) FROM ct_wanted WHERE school_id=688 AND status=0;      -- 5
--   SELECT COUNT(*) FROM ct_product WHERE school_id=688 AND status=0;     -- 11（5 服务 + 6 二手）
-- 清理语句（需要时手动执行）：
--   DELETE FROM ct_product_image WHERE product_id BETWEEN 88501 AND 88516;
--   DELETE FROM ct_product      WHERE id BETWEEN 88501 AND 88516;
--   DELETE FROM ct_wanted       WHERE id IN (100,101,102,103,104);
--   DELETE FROM ct_user         WHERE id BETWEEN 9000101 AND 9000105;
-- =====================================================================
