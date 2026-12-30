-- =====================================================================
-- 萍乡学院（school_id=688）内容供给补充：每个一级分类补到 8 件在售
-- 生成时间：2026-11-17；幂等（按固定 id 判重），可重复执行
-- 图片：本站 /mk/upload/2026/11/17/px2_*.jpg（每件一张，互不重复）
-- =====================================================================
SET NAMES utf8mb4;

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88701, 688, 9000101, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='服务'),
  '简历修改 求职实习 1v1',
  '帮改简历，纠错排版、突出实习和项目经历，中文英文都行。先发我原稿，24 小时内给第一版，改到满意为止。',
  15.00, 60.00, 1, '/mk/upload/2026/11/17/px2_resume_20261117.jpg', 1, 0, '线上交付 / 约面交',
  'px_jianli', 0, 12, 1, NOW() - INTERVAL 30 MINUTE, NOW() - INTERVAL 30 MINUTE, NOW() - INTERVAL 30 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88701);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88702, 688, 9000102, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='服务'),
  '证件照拍摄 精修出片',
  '自带相机和补光灯，拍证件照、社团形象照、毕业写真都可以。精修底片全给，需要打印可代打，一张 2 元。',
  20.00, 80.00, 1, '/mk/upload/2026/11/17/px2_idphoto_20261117.jpg', 1, 0, '校园内 / 约拍摄点',
  'px_zhengjianzhao', 0, 19, 4, NOW() - INTERVAL 41 MINUTE, NOW() - INTERVAL 41 MINUTE, NOW() - INTERVAL 41 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88702);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88703, 688, 9000103, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='服务'),
  '论文格式排版 按学校模板',
  '只做格式排版：目录、页眉页脚、参考文献格式、图表编号按学校模板调好。不代写内容，交稿前可先看样稿。',
  10.00, 40.00, 1, '/mk/upload/2026/11/17/px2_thesis_20261117.jpg', 1, 0, '线上交付',
  'px_paiban', 0, 26, 7, NOW() - INTERVAL 52 MINUTE, NOW() - INTERVAL 52 MINUTE, NOW() - INTERVAL 52 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88703);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88704, 688, 9000104, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='服务'),
  '电脑清灰重装系统',
  '笔记本清灰换硅脂、重装系统、装常用软件，卡顿发热都能处理。上门服务，30 元起，硬件问题先帮你看清楚再报价。',
  30.00, 90.00, 1, '/mk/upload/2026/11/17/px2_pcrepair_20261117.jpg', 1, 0, '上门宿舍 / 约地点',
  'px_qinghui', 0, 33, 1, NOW() - INTERVAL 63 MINUTE, NOW() - INTERVAL 63 MINUTE, NOW() - INTERVAL 63 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88704);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88705, 688, 9000105, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='跑腿'),
  '代买奶茶咖啡 送到楼下',
  '去奶茶店、咖啡店代买，送到你宿舍楼下，一单 4 元跑腿费，饮品钱你出。下午和晚自习前都能接。',
  4.00, NULL, 0, '/mk/upload/2026/11/17/px2_milktea_20261117.jpg', 1, 0, '奶茶店 / 宿舍楼下',
  'px_naicha', 0, 40, 4, NOW() - INTERVAL 74 MINUTE, NOW() - INTERVAL 74 MINUTE, NOW() - INTERVAL 74 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88705);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88706, 688, 9000101, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='跑腿'),
  '食堂代排队 高峰期',
  '中午 11:40-12:20 食堂排队人多，可以帮你排，你到点过来直接打饭。一次 3 元，提前 10 分钟微信说。',
  3.00, NULL, 0, '/mk/upload/2026/11/17/px2_queue_20261117.jpg', 1, 0, '一食堂 / 二食堂',
  'px_paidui', 0, 47, 7, NOW() - INTERVAL 85 MINUTE, NOW() - INTERVAL 85 MINUTE, NOW() - INTERVAL 85 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88706);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88707, 688, 9000102, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='跑腿'),
  '代打印 打印店送到宿舍',
  '论文、课件、资料都能代打，黑白 0.2 元/页，彩色另算。发文件给我，打印好送到宿舍楼下，跑腿费 2 元。',
  2.00, NULL, 0, '/mk/upload/2026/11/17/px2_print_20261117.jpg', 1, 0, '打印店 / 宿舍楼下',
  'px_dayin', 0, 54, 1, NOW() - INTERVAL 96 MINUTE, NOW() - INTERVAL 96 MINUTE, NOW() - INTERVAL 96 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88707);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88708, 688, 9000103, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='跑腿'),
  '宿舍搬家 大件搬运',
  '换宿舍、毕业搬行李，箱子被褥都能搬，25 元起，楼层高的另议。有小推车，一趟能搬不少。',
  25.00, NULL, 0, '/mk/upload/2026/11/17/px2_moving_20261117.jpg', 1, 0, '宿舍楼 / 校内任意楼',
  'px_banjia', 0, 61, 4, NOW() - INTERVAL 107 MINUTE, NOW() - INTERVAL 107 MINUTE, NOW() - INTERVAL 107 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88708);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88709, 688, 9000104, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='跑腿'),
  '自习室代占座',
  '早上帮你占座，放书占位拍照给你确认，一次 5 元。只占座不代签到、不代上课，占不到不收费。',
  5.00, NULL, 0, '/mk/upload/2026/11/17/px2_seat_20261117.jpg', 1, 0, '图书馆 / 教学楼自习室',
  'px_zhanzuo', 0, 68, 7, NOW() - INTERVAL 118 MINUTE, NOW() - INTERVAL 118 MINUTE, NOW() - INTERVAL 118 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88709);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88710, 688, 9000105, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='跑腿'),
  '代还书借书 图书馆',
  '顺路帮还书、借书，一次 3 元。把书和借阅码给我，还完拍照给你，超期罚款你自己处理。',
  3.00, NULL, 0, '/mk/upload/2026/11/17/px2_library_20261117.jpg', 1, 0, '图书馆一楼',
  'px_huanshu', 0, 15, 1, NOW() - INTERVAL 129 MINUTE, NOW() - INTERVAL 129 MINUTE, NOW() - INTERVAL 129 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88710);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88711, 688, 9000101, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='数码'),
  'iPad 9代 64G WiFi版',
  '自用 iPad 9 代，64G WiFi 版，无维修无磕碰，电池健康正常。带原装充电器和保护壳，当面验机。',
  1250.00, 2499.00, 2, '/mk/upload/2026/11/17/px2_ipad_20261117.jpg', 1, 0, '图书馆门口 / 宿舍楼下',
  'px_ipad', 0, 22, 4, NOW() - INTERVAL 140 MINUTE, NOW() - INTERVAL 140 MINUTE, NOW() - INTERVAL 140 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88711);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88712, 688, 9000102, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='数码'),
  '罗技 M330 无线鼠标',
  '罗技 M330 静音无线鼠标，用了一个学期，功能完好，附电池。适合图书馆自习不吵人。',
  45.00, 99.00, 1, '/mk/upload/2026/11/17/px2_mouse_20261117.jpg', 1, 0, '宿舍楼下 / 教学楼',
  'px_mouse', 0, 29, 7, NOW() - INTERVAL 151 MINUTE, NOW() - INTERVAL 151 MINUTE, NOW() - INTERVAL 151 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88712);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88713, 688, 9000103, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='数码'),
  '小米充电宝 10000mAh',
  '小米 10000mAh 充电宝，双口输出，容量正常不掉电。外壳有点使用痕迹，不影响使用。',
  35.00, 79.00, 2, '/mk/upload/2026/11/17/px2_powerbank_20261117.jpg', 1, 0, '宿舍楼下',
  'px_powerbank', 0, 36, 1, NOW() - INTERVAL 162 MINUTE, NOW() - INTERVAL 162 MINUTE, NOW() - INTERVAL 162 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88713);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88714, 688, 9000104, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='数码'),
  'Kindle Paperwhite 4 8G',
  'Kindle 青春版 4 代，8G，背光正常，屏幕无划痕，带原装保护套。看书很省眼，毕业出。',
  280.00, 998.00, 2, '/mk/upload/2026/11/17/px2_kindle_20261117.jpg', 1, 0, '图书馆门口',
  'px_kindle', 0, 43, 4, NOW() - INTERVAL 173 MINUTE, NOW() - INTERVAL 173 MINUTE, NOW() - INTERVAL 173 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88714);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88715, 688, 9000105, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='数码'),
  'AOC 24寸 显示器',
  'AOC 24 寸 IPS 显示器，HDMI 接口，无亮点坏点，配电源线和 HDMI 线。宿舍桌面升级首选。',
  320.00, 699.00, 2, '/mk/upload/2026/11/17/px2_monitor_20261117.jpg', 1, 0, '校外自提 / 校内约',
  'px_monitor', 0, 50, 7, NOW() - INTERVAL 184 MINUTE, NOW() - INTERVAL 184 MINUTE, NOW() - INTERVAL 184 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88715);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88716, 688, 9000101, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='数码'),
  '机械键盘 87键 青轴',
  '87 键青轴机械键盘，手感清脆，灯效正常，键帽无打油。带原装数据线，打字写代码都合适。',
  110.00, 299.00, 2, '/mk/upload/2026/11/17/px2_keyboard_20261117.jpg', 1, 0, '宿舍楼下',
  'px_keyboard2', 0, 57, 1, NOW() - INTERVAL 195 MINUTE, NOW() - INTERVAL 195 MINUTE, NOW() - INTERVAL 195 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88716);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88717, 688, 9000102, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='数码'),
  'Type-C 七合一扩展坞',
  '七合一 Type-C 扩展坞，HDMI+USB3.0+读卡器都有，接笔记本外接显示器很稳。买了新的所以出。',
  40.00, 129.00, 1, '/mk/upload/2026/11/17/px2_usbhub_20261117.jpg', 1, 0, '宿舍楼下 / 图书馆',
  'px_dock', 0, 64, 4, NOW() - INTERVAL 206 MINUTE, NOW() - INTERVAL 206 MINUTE, NOW() - INTERVAL 206 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88717);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88718, 688, 9000103, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='图书'),
  '高等数学 同济第七版 上下册',
  '同济第七版高等数学上下册，笔记不多，重点章节有划线，不影响阅读。两本一起出。',
  25.00, 78.00, 2, '/mk/upload/2026/11/17/px2_mathbook_20261117.jpg', 1, 0, '图书馆门口',
  'px_gaoshu', 0, 71, 7, NOW() - INTERVAL 217 MINUTE, NOW() - INTERVAL 217 MINUTE, NOW() - INTERVAL 217 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88718);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88719, 688, 9000104, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='图书'),
  '数据结构 C语言版 严蔚敏',
  '严蔚敏数据结构 C 语言版，考研和课程都用得上，书角有点磨，内页干净。',
  18.00, 45.00, 2, '/mk/upload/2026/11/17/px2_dsbook_20261117.jpg', 1, 0, '教学楼 / 图书馆',
  'px_shuju', 0, 18, 1, NOW() - INTERVAL 228 MINUTE, NOW() - INTERVAL 228 MINUTE, NOW() - INTERVAL 228 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88719);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88720, 688, 9000105, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='图书'),
  '考研英语 黄皮书真题',
  '考研英语黄皮书真题解析，2015-2024 都有，做过一部分，答案页完整。适合二战或起步晚的同学。',
  30.00, 89.00, 2, '/mk/upload/2026/11/17/px2_engbook_20261117.jpg', 1, 0, '图书馆门口',
  'px_kaoyan_eng', 0, 25, 4, NOW() - INTERVAL 239 MINUTE, NOW() - INTERVAL 239 MINUTE, NOW() - INTERVAL 239 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88720);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88721, 688, 9000101, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='图书'),
  '中国近现代史纲要 2025版',
  '2025 版近现代史纲要教材，只上过几节课，几乎没有笔记，考前划重点正好。',
  8.00, 26.00, 1, '/mk/upload/2026/11/17/px2_historybook_20261117.jpg', 1, 0, '教学楼',
  'px_shigang', 0, 32, 7, NOW() - INTERVAL 250 MINUTE, NOW() - INTERVAL 250 MINUTE, NOW() - INTERVAL 250 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88721);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88722, 688, 9000102, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='图书'),
  '会计学原理 教材',
  '会计学原理教材，经管专业必修，附课后题答案打印件。书内页干净，无缺页。',
  15.00, 42.00, 2, '/mk/upload/2026/11/17/px2_accounting_20261117.jpg', 1, 0, '图书馆门口',
  'px_kuaiji', 0, 39, 1, NOW() - INTERVAL 261 MINUTE, NOW() - INTERVAL 261 MINUTE, NOW() - INTERVAL 261 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88722);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88723, 688, 9000103, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='图书'),
  '活着 余华 正版',
  '余华《活着》正版，就读了一遍，书脊平整无折角。很适合睡前看，看完挺久缓不过来。',
  12.00, 35.00, 1, '/mk/upload/2026/11/17/px2_novel1_20261117.jpg', 1, 0, '宿舍楼下',
  'px_huozhe', 0, 46, 4, NOW() - INTERVAL 272 MINUTE, NOW() - INTERVAL 272 MINUTE, NOW() - INTERVAL 272 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88723);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88724, 688, 9000104, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='图书'),
  '平凡的世界 全三册',
  '路遥《平凡的世界》全三册，正版，有少量划线。三本一起出，不单卖。',
  35.00, 108.00, 2, '/mk/upload/2026/11/17/px2_novel2_20261117.jpg', 1, 0, '图书馆门口',
  'px_pingfan', 0, 53, 7, NOW() - INTERVAL 283 MINUTE, NOW() - INTERVAL 283 MINUTE, NOW() - INTERVAL 283 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88724);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88725, 688, 9000105, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='生活'),
  '桌面加湿器 静音',
  '小型桌面加湿器，静音雾量大，USB 供电，宿舍开空调干的时候很实用。清洗过，功能正常。',
  25.00, 89.00, 2, '/mk/upload/2026/11/17/px2_humidifier_20261117.jpg', 1, 0, '宿舍楼下',
  'px_jiaoshiqi', 0, 60, 1, NOW() - INTERVAL 294 MINUTE, NOW() - INTERVAL 294 MINUTE, NOW() - INTERVAL 294 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88725);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88726, 688, 9000101, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='生活'),
  '大号收纳箱 66L',
  '66L 大号收纳箱，带滑轮和盖子，装换季衣服被子刚好。搬宿舍出了，两个一起 35 元。',
  20.00, 45.00, 2, '/mk/upload/2026/11/17/px2_storagebox_20261117.jpg', 1, 0, '宿舍楼下自提',
  'px_shouna', 0, 67, 4, NOW() - INTERVAL 305 MINUTE, NOW() - INTERVAL 305 MINUTE, NOW() - INTERVAL 305 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88726);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88727, 688, 9000102, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='生活'),
  '衣架 20个 加粗',
  '加粗防滑衣架 20 个，没变形没生锈，搬宿舍多出来的。整把出，不单卖。',
  10.00, 25.00, 1, '/mk/upload/2026/11/17/px2_hanger_20261117.jpg', 1, 0, '宿舍楼下',
  'px_yijia', 0, 14, 7, NOW() - INTERVAL 316 MINUTE, NOW() - INTERVAL 316 MINUTE, NOW() - INTERVAL 316 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88727);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88728, 688, 9000103, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='生活'),
  '保温杯 500ml 316钢',
  '316 不锈钢保温杯 500ml，保温 8 小时没问题，杯盖无漏水。洗得很干净，介意勿拍。',
  30.00, 89.00, 2, '/mk/upload/2026/11/17/px2_thermos_20261117.jpg', 1, 0, '教学楼 / 宿舍楼下',
  'px_baowenbei', 0, 21, 1, NOW() - INTERVAL 327 MINUTE, NOW() - INTERVAL 327 MINUTE, NOW() - INTERVAL 327 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88728);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88729, 688, 9000104, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='生活'),
  '自动折叠雨伞',
  '自动折叠雨伞，一键开合，骨架完好，伞面有轻微使用痕迹。萍乡雨多，备一把在宿舍很方便。',
  15.00, 39.00, 2, '/mk/upload/2026/11/17/px2_umbrella_20261117.jpg', 1, 0, '宿舍楼下',
  'px_yusan', 0, 28, 4, NOW() - INTERVAL 338 MINUTE, NOW() - INTERVAL 338 MINUTE, NOW() - INTERVAL 338 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88729);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88730, 688, 9000105, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='生活'),
  '洗衣液 2kg 蓝月亮',
  '蓝月亮洗衣液 2kg 全新未开封，囤多了用不完。日期新鲜，宿舍手洗机洗都能用。',
  18.00, 35.00, 0, '/mk/upload/2026/11/17/px2_detergent_20261117.jpg', 1, 0, '宿舍楼下',
  'px_xiyiyie', 0, 35, 7, NOW() - INTERVAL 349 MINUTE, NOW() - INTERVAL 349 MINUTE, NOW() - INTERVAL 349 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88730);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88731, 688, 9000101, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='美妆'),
  '兰蔻小黑瓶 7ml 小样',
  '兰蔻小黑瓶精华 7ml 小样，专柜赠品未拆封，正品可查批次。一次买多了，出一支。',
  60.00, 120.00, 0, '/mk/upload/2026/11/17/px2_serum_20261117.jpg', 1, 0, '宿舍楼下 / 教学楼',
  'px_lancome', 0, 42, 1, NOW() - INTERVAL 360 MINUTE, NOW() - INTERVAL 360 MINUTE, NOW() - INTERVAL 360 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88731);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88732, 688, 9000102, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='美妆'),
  '化妆刷套装 12支',
  '12 支化妆刷套装，带收纳包，刷毛柔软不掉毛。用过几次都清洗过，适合新手入门。',
  20.00, 59.00, 2, '/mk/upload/2026/11/17/px2_brush_20261117.jpg', 1, 0, '宿舍楼下',
  'px_shuazi', 0, 49, 4, NOW() - INTERVAL 371 MINUTE, NOW() - INTERVAL 371 MINUTE, NOW() - INTERVAL 371 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88732);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88733, 688, 9000103, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='美妆'),
  '贝德玛卸妆水 500ml',
  '贝德玛粉水 500ml，用了三分之一，保质期到 2027 年。敏感肌可用，剩的量还很多。',
  45.00, 118.00, 2, '/mk/upload/2026/11/17/px2_cleanser_20261117.jpg', 1, 0, '宿舍楼下',
  'px_bioderma', 0, 56, 7, NOW() - INTERVAL 382 MINUTE, NOW() - INTERVAL 382 MINUTE, NOW() - INTERVAL 382 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88733);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88734, 688, 9000104, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='美妆'),
  '补水面膜 一盒10片',
  '补水面膜一盒 10 片，全新未拆，保质期新鲜。买多了用不完，便宜出。',
  20.00, 45.00, 0, '/mk/upload/2026/11/17/px2_mask_20261117.jpg', 1, 0, '宿舍楼下',
  'px_mianmo', 0, 63, 1, NOW() - INTERVAL 393 MINUTE, NOW() - INTERVAL 393 MINUTE, NOW() - INTERVAL 393 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88734);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88735, 688, 9000105, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='美妆'),
  '卷发棒 32mm',
  '32mm 卷发棒，恒温不伤发，加热快。用了几次，功能正常，带原装盒。宿舍限电的注意功率。',
  35.00, 99.00, 2, '/mk/upload/2026/11/17/px2_curler_20261117.jpg', 1, 0, '宿舍楼下',
  'px_juanfa', 0, 70, 4, NOW() - INTERVAL 404 MINUTE, NOW() - INTERVAL 404 MINUTE, NOW() - INTERVAL 404 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88735);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88736, 688, 9000101, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='美妆'),
  '大牌香水小样 3支',
  '三支大牌香水小样，都是专柜赠品未开封，味道偏清新花果调。三支一起出，不单支。',
  30.00, 80.00, 0, '/mk/upload/2026/11/17/px2_perfume_20261117.jpg', 1, 0, '教学楼 / 宿舍楼下',
  'px_xiangshui', 0, 17, 7, NOW() - INTERVAL 415 MINUTE, NOW() - INTERVAL 415 MINUTE, NOW() - INTERVAL 415 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88736);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88737, 688, 9000102, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='美妆'),
  '指甲油套装 6色',
  '6 色指甲油套装，颜色日常，刷头好用。只用过两瓶各一次，其余没开过。',
  15.00, 39.00, 2, '/mk/upload/2026/11/17/px2_nailpolish_20261117.jpg', 1, 0, '宿舍楼下',
  'px_zhijiayou', 0, 24, 1, NOW() - INTERVAL 426 MINUTE, NOW() - INTERVAL 426 MINUTE, NOW() - INTERVAL 426 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88737);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88738, 688, 9000103, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='宿舍好物'),
  '床上书桌 可折叠',
  '可折叠床上书桌，带杯槽和卡槽，躺着看书刷剧都方便。桌面无划痕，折叠后不占地方。',
  25.00, 69.00, 2, '/mk/upload/2026/11/17/px2_lapdesk_20261117.jpg', 1, 0, '宿舍楼下自提',
  'px_chuangzhuo', 0, 31, 4, NOW() - INTERVAL 437 MINUTE, NOW() - INTERVAL 437 MINUTE, NOW() - INTERVAL 437 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88738);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88739, 688, 9000104, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='宿舍好物'),
  '宿舍楼梯垫 防滑6片',
  '上铺楼梯防滑垫 6 片装，踩着不冰脚也不打滑。装过一次又拆了，几乎全新。',
  12.00, 25.00, 1, '/mk/upload/2026/11/17/px2_ladderpad_20261117.jpg', 1, 0, '宿舍楼下',
  'px_loutidian', 0, 38, 7, NOW() - INTERVAL 448 MINUTE, NOW() - INTERVAL 448 MINUTE, NOW() - INTERVAL 448 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88739);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88740, 688, 9000105, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='宿舍好物'),
  '折叠晾衣架 阳台神器',
  '折叠晾衣架，展开能挂十几件，阳台小的宿舍很实用。收起来靠墙放，不占过道。',
  15.00, 39.00, 2, '/mk/upload/2026/11/17/px2_dryingrack_20261117.jpg', 1, 0, '宿舍楼下',
  'px_liangyijia', 0, 45, 1, NOW() - INTERVAL 459 MINUTE, NOW() - INTERVAL 459 MINUTE, NOW() - INTERVAL 459 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88740);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88741, 688, 9000101, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='宿舍好物'),
  'USB 小夜灯 护眼',
  'USB 小夜灯，三档亮度可调，晚上熄灯后看书不刺眼。插充电宝就能用，几乎全新。',
  10.00, 25.00, 1, '/mk/upload/2026/11/17/px2_nightlight_20261117.jpg', 1, 0, '宿舍楼下',
  'px_yedeng', 0, 52, 4, NOW() - INTERVAL 470 MINUTE, NOW() - INTERVAL 470 MINUTE, NOW() - INTERVAL 470 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88741);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88742, 688, 9000102, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='宿舍好物'),
  '衣柜分层隔板 4个',
  '衣柜分层隔板 4 个装，免打孔可伸缩，全新未拆。宿舍衣柜太深，分层后好找衣服。',
  18.00, 39.00, 0, '/mk/upload/2026/11/17/px2_shelfdivider_20261117.jpg', 1, 0, '宿舍楼下',
  'px_geban', 0, 59, 7, NOW() - INTERVAL 481 MINUTE, NOW() - INTERVAL 481 MINUTE, NOW() - INTERVAL 481 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88742);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88743, 688, 9000103, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='宿舍好物'),
  '多层鞋架 防尘',
  '四层防尘鞋架，能放 12 双鞋，带防尘罩。组装过一次，螺丝配件齐全。',
  22.00, 55.00, 2, '/mk/upload/2026/11/17/px2_shoerack_20261117.jpg', 1, 0, '宿舍楼下自提',
  'px_xiejia', 0, 66, 1, NOW() - INTERVAL 492 MINUTE, NOW() - INTERVAL 492 MINUTE, NOW() - INTERVAL 492 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88743);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88744, 688, 9000104, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='宿舍好物'),
  '桌面收纳盒 三件套',
  '桌面收纳三件套，放文具、化妆品、充电线都合适，抽屉顺滑。搬宿舍清出来的。',
  12.00, 29.00, 1, '/mk/upload/2026/11/17/px2_deskorganizer_20261117.jpg', 1, 0, '宿舍楼下',
  'px_shounahe', 0, 13, 4, NOW() - INTERVAL 503 MINUTE, NOW() - INTERVAL 503 MINUTE, NOW() - INTERVAL 503 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88744);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88745, 688, 9000105, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='其他'),
  '自行车 二手通勤',
  '二手通勤自行车，刹车变速都正常，刚上过油。带车锁，校内骑了两年，毕业出。可当面试骑。',
  180.00, 599.00, 2, '/mk/upload/2026/11/17/px2_bike_20261117.jpg', 1, 0, '宿舍楼下 / 车棚',
  'px_zixingche', 0, 20, 7, NOW() - INTERVAL 514 MINUTE, NOW() - INTERVAL 514 MINUTE, NOW() - INTERVAL 514 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88745);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88746, 688, 9000101, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='其他'),
  '斯伯丁篮球 7号',
  '斯伯丁 7 号篮球，室内外都能打，气足无鼓包。打了一学期，表皮有正常磨损。',
  60.00, 159.00, 2, '/mk/upload/2026/11/17/px2_basketball_20261117.jpg', 1, 0, '篮球场 / 宿舍楼下',
  'px_lanqiu', 0, 27, 1, NOW() - INTERVAL 525 MINUTE, NOW() - INTERVAL 525 MINUTE, NOW() - INTERVAL 525 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88746);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88747, 688, 9000102, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='其他'),
  '41寸 民谣吉他',
  '41 寸民谣吉他，带琴包、拨片和变调夹。琴颈直，音准没问题，面板有轻微使用痕迹。',
  280.00, 699.00, 3, '/mk/upload/2026/11/17/px2_guitar_20261117.jpg', 1, 0, '宿舍楼下自提',
  'px_jita', 0, 34, 4, NOW() - INTERVAL 536 MINUTE, NOW() - INTERVAL 536 MINUTE, NOW() - INTERVAL 536 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88747);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88748, 688, 9000103, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='其他'),
  '24寸 行李箱',
  '24 寸万向轮行李箱，密码锁正常，内衬干净。搬家用过一次，毕业换大的所以出。',
  90.00, 299.00, 2, '/mk/upload/2026/11/17/px2_suitcase_20261117.jpg', 1, 0, '宿舍楼下',
  'px_xinglixiang', 0, 41, 7, NOW() - INTERVAL 547 MINUTE, NOW() - INTERVAL 547 MINUTE, NOW() - INTERVAL 547 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88748);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88749, 688, 9000104, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='其他'),
  '滑板 双翘',
  '双翘滑板，板面防滑砂完好，轮子顺滑，适合新手练动作。带护具的话再加 20。',
  70.00, 199.00, 2, '/mk/upload/2026/11/17/px2_skateboard_20261117.jpg', 1, 0, '操场 / 宿舍楼下',
  'px_huaban', 0, 48, 1, NOW() - INTERVAL 558 MINUTE, NOW() - INTERVAL 558 MINUTE, NOW() - INTERVAL 558 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88749);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88750, 688, 9000105, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='其他'),
  '羽毛球拍 一对',
  '羽毛球拍一对，碳素拍杆，拉线还紧，带拍套。和室友打了一学期，现在用不上了。',
  45.00, 129.00, 2, '/mk/upload/2026/11/17/px2_badminton_20261117.jpg', 1, 0, '体育馆 / 宿舍楼下',
  'px_yumaoqiu', 0, 55, 4, NOW() - INTERVAL 569 MINUTE, NOW() - INTERVAL 569 MINUTE, NOW() - INTERVAL 569 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88750);

INSERT INTO `ct_product`
  (`id`, `school_id`, `seller_id`, `category_id`, `title`, `description`, `price`, `orig_price`,
   `cond_level`, `cover_url`, `image_count`, `delivery_type`, `meet_place`,
   `contact_wechat`, `status`, `view_count`, `favorite_count`, `rank_time`, `onsale_time`, `create_time`)
SELECT 88751, 688, 9000101, (SELECT id FROM `ct_category` WHERE `parent_id`=0 AND `name`='其他'),
  '哑铃 5kg 一对',
  '包胶哑铃 5kg 一对，宿舍健身够用，不伤地板。练了半年，现在去健身房了所以出。',
  40.00, 99.00, 2, '/mk/upload/2026/11/17/px2_dumbbell_20261117.jpg', 1, 0, '宿舍楼下自提',
  'px_yaling', 0, 62, 7, NOW() - INTERVAL 580 MINUTE, NOW() - INTERVAL 580 MINUTE, NOW() - INTERVAL 580 MINUTE
WHERE NOT EXISTS (SELECT 1 FROM `ct_product` WHERE `id` = 88751);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88701, '/mk/upload/2026/11/17/px2_resume_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88701 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88702, '/mk/upload/2026/11/17/px2_idphoto_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88702 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88703, '/mk/upload/2026/11/17/px2_thesis_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88703 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88704, '/mk/upload/2026/11/17/px2_pcrepair_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88704 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88705, '/mk/upload/2026/11/17/px2_milktea_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88705 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88706, '/mk/upload/2026/11/17/px2_queue_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88706 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88707, '/mk/upload/2026/11/17/px2_print_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88707 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88708, '/mk/upload/2026/11/17/px2_moving_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88708 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88709, '/mk/upload/2026/11/17/px2_seat_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88709 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88710, '/mk/upload/2026/11/17/px2_library_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88710 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88711, '/mk/upload/2026/11/17/px2_ipad_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88711 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88712, '/mk/upload/2026/11/17/px2_mouse_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88712 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88713, '/mk/upload/2026/11/17/px2_powerbank_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88713 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88714, '/mk/upload/2026/11/17/px2_kindle_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88714 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88715, '/mk/upload/2026/11/17/px2_monitor_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88715 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88716, '/mk/upload/2026/11/17/px2_keyboard_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88716 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88717, '/mk/upload/2026/11/17/px2_usbhub_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88717 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88718, '/mk/upload/2026/11/17/px2_mathbook_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88718 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88719, '/mk/upload/2026/11/17/px2_dsbook_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88719 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88720, '/mk/upload/2026/11/17/px2_engbook_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88720 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88721, '/mk/upload/2026/11/17/px2_historybook_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88721 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88722, '/mk/upload/2026/11/17/px2_accounting_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88722 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88723, '/mk/upload/2026/11/17/px2_novel1_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88723 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88724, '/mk/upload/2026/11/17/px2_novel2_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88724 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88725, '/mk/upload/2026/11/17/px2_humidifier_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88725 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88726, '/mk/upload/2026/11/17/px2_storagebox_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88726 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88727, '/mk/upload/2026/11/17/px2_hanger_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88727 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88728, '/mk/upload/2026/11/17/px2_thermos_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88728 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88729, '/mk/upload/2026/11/17/px2_umbrella_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88729 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88730, '/mk/upload/2026/11/17/px2_detergent_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88730 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88731, '/mk/upload/2026/11/17/px2_serum_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88731 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88732, '/mk/upload/2026/11/17/px2_brush_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88732 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88733, '/mk/upload/2026/11/17/px2_cleanser_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88733 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88734, '/mk/upload/2026/11/17/px2_mask_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88734 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88735, '/mk/upload/2026/11/17/px2_curler_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88735 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88736, '/mk/upload/2026/11/17/px2_perfume_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88736 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88737, '/mk/upload/2026/11/17/px2_nailpolish_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88737 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88738, '/mk/upload/2026/11/17/px2_lapdesk_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88738 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88739, '/mk/upload/2026/11/17/px2_ladderpad_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88739 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88740, '/mk/upload/2026/11/17/px2_dryingrack_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88740 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88741, '/mk/upload/2026/11/17/px2_nightlight_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88741 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88742, '/mk/upload/2026/11/17/px2_shelfdivider_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88742 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88743, '/mk/upload/2026/11/17/px2_shoerack_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88743 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88744, '/mk/upload/2026/11/17/px2_deskorganizer_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88744 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88745, '/mk/upload/2026/11/17/px2_bike_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88745 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88746, '/mk/upload/2026/11/17/px2_basketball_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88746 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88747, '/mk/upload/2026/11/17/px2_guitar_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88747 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88748, '/mk/upload/2026/11/17/px2_suitcase_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88748 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88749, '/mk/upload/2026/11/17/px2_skateboard_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88749 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88750, '/mk/upload/2026/11/17/px2_badminton_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88750 AND `sort`=0);

INSERT INTO `ct_product_image` (`product_id`, `url`, `thumb_url`, `sort`)
SELECT * FROM (SELECT 88751, '/mk/upload/2026/11/17/px2_dumbbell_20261117.jpg', '', 0) tmp
WHERE NOT EXISTS (SELECT 1 FROM `ct_product_image` WHERE `product_id`=88751 AND `sort`=0);


-- 校验：各分类在售数量（应为 8 件及以上）
SELECT c.name, COUNT(p.id) AS on_sale
FROM `ct_category` c
LEFT JOIN `ct_product` p ON p.category_id=c.id AND p.school_id=688 AND p.status=0
WHERE c.parent_id=0 AND c.status=0
GROUP BY c.id ORDER BY c.sort;
