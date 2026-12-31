-- =====================================================================
-- 萍乡学院（school_id = 688）冷启动种子数据（2026-12-31）
-- 适用版本：Flyway V15+（纯信息撮合 v2.0 + 极简发布 V1，允许售价 0=面议、预算可空）
-- 图片目录：/opt/campus-market/data/upload/seed/coldstart/（46 张压缩 JPG）
--   对外 URL：/mk/upload/seed/coldstart/*.jpg
-- 幂等性：按 openid / (school_id, seller_id, title) / (product_id, url) 判重，可重复执行
-- 种子标识：ct_user.openid LIKE 'coldstart_px_%'，不含真实手机号/微信/QQ
--
-- 一键清理（待真实用户起量后按需执行）：
--   DELETE FROM ct_product_image WHERE url LIKE '/mk/upload/seed/coldstart/%';
--   DELETE p FROM ct_product p JOIN ct_user u ON u.id = p.seller_id WHERE u.openid LIKE 'coldstart_px_%';
--   DELETE w FROM ct_wanted w JOIN ct_user u ON u.id = w.user_id WHERE u.openid LIKE 'coldstart_px_%';
--   DELETE FROM ct_user WHERE openid LIKE 'coldstart_px_%';
--   -- 清理磁盘图片：rm -rf /opt/campus-market/data/upload/seed/coldstart
-- =====================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 1. 种子同学账号（10 位，school_id = 688）
-- ---------------------------------------------------------------------
INSERT IGNORE INTO ct_user (openid, nickname, avatar, school_id, status, agreement_version, agreement_time, last_login_time) VALUES
  ('coldstart_px_01', '阿橘在赶ddl',   '/mk/upload/seed/coldstart/avatar-01.jpg', 688, 0, 'v1.0', NOW(), DATE_SUB(NOW(), INTERVAL 2 HOUR)),
  ('coldstart_px_02', '南风吹过操场', '/mk/upload/seed/coldstart/avatar-02.jpg', 688, 0, 'v1.0', NOW(), DATE_SUB(NOW(), INTERVAL 4 HOUR)),
  ('coldstart_px_03', '小林不想早八', '/mk/upload/seed/coldstart/avatar-03.jpg', 688, 0, 'v1.0', NOW(), DATE_SUB(NOW(), INTERVAL 1 HOUR)),
  ('coldstart_px_04', '冰美式加两份', '/mk/upload/seed/coldstart/avatar-04.jpg', 688, 0, 'v1.0', NOW(), DATE_SUB(NOW(), INTERVAL 6 HOUR)),
  ('coldstart_px_05', '羽毛球小分队', '/mk/upload/seed/coldstart/avatar-05.jpg', 688, 0, 'v1.0', NOW(), DATE_SUB(NOW(), INTERVAL 3 HOUR)),
  ('coldstart_px_06', '晚安月亮岛',   '/mk/upload/seed/coldstart/avatar-06.jpg', 688, 0, 'v1.0', NOW(), DATE_SUB(NOW(), INTERVAL 8 HOUR)),
  ('coldstart_px_07', '软糖与旧书店', '/mk/upload/seed/coldstart/avatar-07.jpg', 688, 0, 'v1.0', NOW(), DATE_SUB(NOW(), INTERVAL 5 HOUR)),
  ('coldstart_px_08', '骑车去一食堂', '/mk/upload/seed/coldstart/avatar-08.jpg', 688, 0, 'v1.0', NOW(), DATE_SUB(NOW(), INTERVAL 7 HOUR)),
  ('coldstart_px_09', '熬夜调色中',   '/mk/upload/seed/coldstart/avatar-09.jpg', 688, 0, 'v1.0', NOW(), DATE_SUB(NOW(), INTERVAL 2 HOUR)),
  ('coldstart_px_10', '橘子汽水',     '/mk/upload/seed/coldstart/avatar-10.jpg', 688, 0, 'v1.0', NOW(), DATE_SUB(NOW(), INTERVAL 3 HOUR));

SELECT id INTO @u1  FROM ct_user WHERE openid = 'coldstart_px_01';
SELECT id INTO @u2  FROM ct_user WHERE openid = 'coldstart_px_02';
SELECT id INTO @u3  FROM ct_user WHERE openid = 'coldstart_px_03';
SELECT id INTO @u4  FROM ct_user WHERE openid = 'coldstart_px_04';
SELECT id INTO @u5  FROM ct_user WHERE openid = 'coldstart_px_05';
SELECT id INTO @u6  FROM ct_user WHERE openid = 'coldstart_px_06';
SELECT id INTO @u7  FROM ct_user WHERE openid = 'coldstart_px_07';
SELECT id INTO @u8  FROM ct_user WHERE openid = 'coldstart_px_08';
SELECT id INTO @u9  FROM ct_user WHERE openid = 'coldstart_px_09';
SELECT id INTO @u10 FROM ct_user WHERE openid = 'coldstart_px_10';

-- ---------------------------------------------------------------------
-- 2. 商品与服务（36 件，覆盖 8 个启用分类；发布时间错开近 6 天）
--    cat: 1数码 4图书 5生活 9美妆 10其他 25服务 26跑腿 27宿舍好物
--    cond: 1全新 2几乎全新 3轻微使用 4明显使用
-- ---------------------------------------------------------------------
INSERT INTO ct_product (
  school_id, seller_id, category_id, title, description,
  price, orig_price, cond_level, cover_url, image_count,
  delivery_type, meet_place, contact_wechat, contact_qq,
  status, view_count, favorite_count, rank_time, onsale_time, create_time
)
SELECT * FROM (
  -- 数码 (7)
  SELECT 688 AS school_id, @u3 AS seller_id, 1 AS category_id,
    '罗技 G304 无线鼠标 白色' AS title,
    '去年双十一入手，白色磨砂壳几乎没怎么用，换了轻量鼠标所以出掉。原装接收器在，按键清脆无双击，电池新换没多久。图书馆东门或一食堂门口当面验货。' AS description,
    95.00 AS price, 199.00 AS orig_price, 2 AS cond_level,
    '/mk/upload/seed/coldstart/digital-01.jpg' AS cover_url, 1 AS image_count,
    0 AS delivery_type, '图书馆东门' AS meet_place, '' AS contact_wechat, '' AS contact_qq,
    0 AS status, 146 AS view_count, 9 AS favorite_count,
    DATE_SUB(NOW(), INTERVAL 2 HOUR) AS rank_time, DATE_SUB(NOW(), INTERVAL 2 HOUR) AS onsale_time, DATE_SUB(NOW(), INTERVAL 2 HOUR) AS create_time
  UNION ALL SELECT 688, @u1, 1, '小米 20000mAh 充电宝 快充版',
    '大容量出门很安心，支持双向快充，附带一根短的 Type-C 数据线。外壳有一点点日常放包里的小划痕，电量健康度挺好的，可当场插上试充。',
    55.00, 129.00, 3, '/mk/upload/seed/coldstart/digital-02.jpg', 1, 0, '二食堂门口', '', '', 0, 98, 6,
    DATE_SUB(NOW(), INTERVAL 14 HOUR), DATE_SUB(NOW(), INTERVAL 14 HOUR), DATE_SUB(NOW(), INTERVAL 14 HOUR)
  UNION ALL SELECT 688, @u6, 1, 'iPad 磁吸触控笔 几乎全新',
    '平时用来记高数笔记，写字不断触、支持防误触和倾斜压感，毕业前整理书桌出了。笔尖几乎没磨损，可带自己平板现场试试手感。',
    75.00, 149.00, 2, '/mk/upload/seed/coldstart/digital-03.jpg', 1, 0, '图书馆大厅', '', '', 0, 132, 11,
    DATE_SUB(NOW(), INTERVAL 27 HOUR), DATE_SUB(NOW(), INTERVAL 27 HOUR), DATE_SUB(NOW(), INTERVAL 27 HOUR)
  UNION ALL SELECT 688, @u4, 1, 'Type-C 七合一扩展坞 铝合金',
    '带 HDMI、3 个 USB 和读卡槽，铝合金外壳散热不错。换了带全接口的电脑闲置，接口全部正常，宿舍区或教学楼交接都行。',
    48.00, 99.00, 3, '/mk/upload/seed/coldstart/digital-04.jpg', 1, 0, '教学楼A栋大厅', '', '', 0, 74, 4,
    DATE_SUB(NOW(), INTERVAL 42 HOUR), DATE_SUB(NOW(), INTERVAL 42 HOUR), DATE_SUB(NOW(), INTERVAL 42 HOUR)
  UNION ALL SELECT 688, @u8, 1, '笔记本铝合金散热支架 可折叠',
    '承重很稳，打字不太晃，多档高度可调，折叠起来塞书包也不占地方。成色很新，一食堂附近自取优先。',
    38.00, 79.00, 2, '/mk/upload/seed/coldstart/digital-05.jpg', 1, 0, '一食堂门口', '', '', 0, 61, 5,
    DATE_SUB(NOW(), INTERVAL 68 HOUR), DATE_SUB(NOW(), INTERVAL 68 HOUR), DATE_SUB(NOW(), INTERVAL 68 HOUR)
  UNION ALL SELECT 688, @u9, 1, '漫步者桌面小音箱 一对',
    '放宿舍听歌看剧音质很舒服，黑木纹颜值挺高，没有破音和底噪。毕业搬不走低价出，男生公寓区可当面试音。',
    65.00, 159.00, 3, '/mk/upload/seed/coldstart/digital-06.jpg', 1, 0, '男生6栋楼下', '', '', 0, 118, 8,
    DATE_SUB(NOW(), INTERVAL 92 HOUR), DATE_SUB(NOW(), INTERVAL 92 HOUR), DATE_SUB(NOW(), INTERVAL 92 HOUR)
  UNION ALL SELECT 688, @u3, 1, '65W 氮化镓充电头+编织数据线',
    '买手机凑单多出来一套，全新未正式使用，只拆开拍了照片。充轻薄本和手机都挺快，小巧不占插排位置。',
    50.00, 89.00, 1, '/mk/upload/seed/coldstart/digital-07.jpg', 1, 0, '菜鸟驿站旁', '', '', 0, 85, 7,
    DATE_SUB(NOW(), INTERVAL 118 HOUR), DATE_SUB(NOW(), INTERVAL 118 HOUR), DATE_SUB(NOW(), INTERVAL 118 HOUR)

  -- 图书 (6)
  UNION ALL SELECT 688, @u7, 4, '高等数学上下册 同济版',
    '两本打包出，贴了章节索引贴方便翻重点，书角轻微磨损，里面几乎没有乱写乱画，课后题大部分留白，适合刚入学或补考复习。',
    20.00, 68.00, 3, '/mk/upload/seed/coldstart/book-01.jpg', 1, 0, '图书馆门口', '', '', 0, 112, 9,
    DATE_SUB(NOW(), INTERVAL 5 HOUR), DATE_SUB(NOW(), INTERVAL 5 HOUR), DATE_SUB(NOW(), INTERVAL 5 HOUR)
  UNION ALL SELECT 688, @u4, 4, '考研英语词汇书+手写空白笔记',
    '上岸出书～词汇书翻过一遍，附赠两支几乎没用完的荧光笔和一本空白横线笔记本。二食堂或图书馆自提。',
    18.00, 56.00, 3, '/mk/upload/seed/coldstart/book-02.jpg', 1, 0, '二食堂门口', '', '', 0, 164, 14,
    DATE_SUB(NOW(), INTERVAL 19 HOUR), DATE_SUB(NOW(), INTERVAL 19 HOUR), DATE_SUB(NOW(), INTERVAL 19 HOUR)
  UNION ALL SELECT 688, @u1, 4, '计算机核心技术+算法参考书 3本',
    '三本精装计算机书打包出，保存得特别干净，无折页无涂画，很适合计科、软工同学平时翻阅和准备实习面试。',
    45.00, 188.00, 2, '/mk/upload/seed/coldstart/book-03.jpg', 1, 0, '实验楼大厅', '', '', 0, 129, 12,
    DATE_SUB(NOW(), INTERVAL 35 HOUR), DATE_SUB(NOW(), INTERVAL 35 HOUR), DATE_SUB(NOW(), INTERVAL 35 HOUR)
  UNION ALL SELECT 688, @u6, 4, '计算机二级 Office 题库 干净无写',
    '考过了用不上，两本刷题册非常干净，没有写过答案，适合下学期准备报二级 Office 的学弟学妹直接用。',
    12.00, 42.00, 2, '/mk/upload/seed/coldstart/book-04.jpg', 1, 0, '女生3栋楼下', '', '', 0, 77, 6,
    DATE_SUB(NOW(), INTERVAL 62 HOUR), DATE_SUB(NOW(), INTERVAL 62 HOUR), DATE_SUB(NOW(), INTERVAL 62 HOUR)
  UNION ALL SELECT 688, @u7, 4, '课外文学小说三本 打包出',
    '平时睡前翻完的几本小说，没有折痕也很新，不想单本折腾了，三本打包带走，喜欢看书的同学联系我。',
    28.00, 96.00, 2, '/mk/upload/seed/coldstart/book-05.jpg', 1, 0, '图书馆咖啡角', '', '', 0, 94, 10,
    DATE_SUB(NOW(), INTERVAL 84 HOUR), DATE_SUB(NOW(), INTERVAL 84 HOUR), DATE_SUB(NOW(), INTERVAL 84 HOUR)
  UNION ALL SELECT 688, @u2, 4, '大学物理+线性代数 辅导练习册',
    '三本辅导书打包出，里面有部分铅笔演算痕迹和重点标注，已经整理得很整齐，便宜出给有需要的同学。',
    16.00, 58.00, 4, '/mk/upload/seed/coldstart/book-06.jpg', 1, 0, '教学楼B栋门口', '', '', 0, 58, 3,
    DATE_SUB(NOW(), INTERVAL 128 HOUR), DATE_SUB(NOW(), INTERVAL 128 HOUR), DATE_SUB(NOW(), INTERVAL 128 HOUR)

  -- 宿舍好物 (5)
  UNION ALL SELECT 688, @u10, 27, '床上小书桌 可折叠带杯托',
    '奶油色桌面很好看，带水杯槽和平板卡槽，桌腿折叠顺畅不晃。学期末收拾东西出了，宿舍楼下自提。',
    22.00, 55.00, 2, '/mk/upload/seed/coldstart/dorm-01.jpg', 1, 0, '女生2栋楼下', '', '', 0, 121, 10,
    DATE_SUB(NOW(), INTERVAL 7 HOUR), DATE_SUB(NOW(), INTERVAL 7 HOUR), DATE_SUB(NOW(), INTERVAL 7 HOUR)
  UNION ALL SELECT 688, @u6, 27, '宿舍遮光床帘 蓝灰色 1.9m',
    '面料很厚实，遮光效果不错，晚上早睡再也不怕室友开灯。已经洗净晒干叠好了，直接挂上就能用。',
    30.00, 78.00, 3, '/mk/upload/seed/coldstart/dorm-02.jpg', 1, 0, '女生3栋楼下', '', '', 0, 88, 7,
    DATE_SUB(NOW(), INTERVAL 23 HOUR), DATE_SUB(NOW(), INTERVAL 23 HOUR), DATE_SUB(NOW(), INTERVAL 23 HOUR)
  UNION ALL SELECT 688, @u10, 27, '透明桌面收纳盒 三层抽屉式',
    '放护肤品、棉签、发夹特别整齐，抽屉抽拉顺滑没裂纹，已擦洗干净。买大了一个收纳柜，这个就闲置出了。',
    15.00, 35.00, 2, '/mk/upload/seed/coldstart/dorm-03.jpg', 1, 0, '女生5栋楼下', '', '', 0, 69, 5,
    DATE_SUB(NOW(), INTERVAL 52 HOUR), DATE_SUB(NOW(), INTERVAL 52 HOUR), DATE_SUB(NOW(), INTERVAL 52 HOUR)
  UNION ALL SELECT 688, @u8, 27, '宿舍小电风扇 USB 夹式静音',
    '浅绿色很清爽，夹在床架上稳稳的，三档风速声音很小，夜里吹也不吵。离校前清理出给留校同学。',
    18.00, 45.00, 3, '/mk/upload/seed/coldstart/dorm-04.jpg', 1, 0, '男生4栋楼下', '', '', 0, 103, 8,
    DATE_SUB(NOW(), INTERVAL 78 HOUR), DATE_SUB(NOW(), INTERVAL 78 HOUR), DATE_SUB(NOW(), INTERVAL 78 HOUR)
  UNION ALL SELECT 688, @u7, 27, '全身穿衣镜 简约白框 离校出',
    '镜面很清晰不变形，白框很百搭，靠墙放不占地方。比较大只限校内自提，可以帮搬到楼下。',
    35.00, 89.00, 3, '/mk/upload/seed/coldstart/dorm-05.jpg', 1, 0, '女生1栋楼下', '', '', 0, 175, 13,
    DATE_SUB(NOW(), INTERVAL 104 HOUR), DATE_SUB(NOW(), INTERVAL 104 HOUR), DATE_SUB(NOW(), INTERVAL 104 HOUR)

  -- 美妆 (5)
  UNION ALL SELECT 688, @u10, 9, '氨基酸洗面奶 全新未拆封',
    '囤货多买了一支，外盒密封完好，保质期还很长。温和不紧绷，敏感肌也可以用，校内当面拿。',
    28.00, 59.00, 1, '/mk/upload/seed/coldstart/beauty-01.jpg', 1, 0, '女生2栋楼下', '', '', 0, 76, 6,
    DATE_SUB(NOW(), INTERVAL 11 HOUR), DATE_SUB(NOW(), INTERVAL 11 HOUR), DATE_SUB(NOW(), INTERVAL 11 HOUR)
  UNION ALL SELECT 688, @u6, 9, '哑光九色眼影盘 仅试色一次',
    '奶茶大地色系日常很百搭，只用手指轻轻试了一个色，几乎全新。买重色系了便宜出，送图上那把小刷子。',
    32.00, 69.00, 2, '/mk/upload/seed/coldstart/beauty-02.jpg', 1, 0, '二食堂门口', '', '', 0, 114, 9,
    DATE_SUB(NOW(), INTERVAL 31 HOUR), DATE_SUB(NOW(), INTERVAL 31 HOUR), DATE_SUB(NOW(), INTERVAL 31 HOUR)
  UNION ALL SELECT 688, @u7, 9, '淡香木质调香水 剩八成多',
    '很干净温柔的木质淡香，喷出来不冲，余量大概还有八成多。最近换了新味道出掉，女生宿舍区可当面闻一下。',
    65.00, 158.00, 3, '/mk/upload/seed/coldstart/beauty-03.jpg', 1, 0, '图书馆西门', '', '', 0, 91, 8,
    DATE_SUB(NOW(), INTERVAL 58 HOUR), DATE_SUB(NOW(), INTERVAL 58 HOUR), DATE_SUB(NOW(), INTERVAL 58 HOUR)
  UNION ALL SELECT 688, @u10, 9, '卷发棒 32mm 负离子恒温',
    '陶瓷涂层不太伤发，加热快，卷完大波浪很自然。剪短发后基本闲置了，线缆完整无破损，顺手送两个抓夹。',
    48.00, 119.00, 2, '/mk/upload/seed/coldstart/beauty-04.jpg', 1, 0, '女生5栋楼下', '', '', 0, 138, 12,
    DATE_SUB(NOW(), INTERVAL 88 HOUR), DATE_SUB(NOW(), INTERVAL 88 HOUR), DATE_SUB(NOW(), INTERVAL 88 HOUR)
  UNION ALL SELECT 688, @u4, 9, '补水保湿面膜 未开封 10片装',
    '活动囤多了用不完，膜布服帖补水挺舒服的，日期新鲜。一盒 10 片低价转给需要的姐妹。',
    30.00, 68.00, 1, '/mk/upload/seed/coldstart/beauty-05.jpg', 1, 0, '菜鸟驿站旁', '', '', 0, 64, 4,
    DATE_SUB(NOW(), INTERVAL 112 HOUR), DATE_SUB(NOW(), INTERVAL 112 HOUR), DATE_SUB(NOW(), INTERVAL 112 HOUR)

  -- 生活 (4)
  UNION ALL SELECT 688, @u4, 5, '奶白保温杯 480ml 几乎全新',
    '不锈钢内胆保温效果很好，晚上装的热水第二天早上还是温的。只用过两次就换大水杯了，已彻底清洗消毒。',
    35.00, 79.00, 2, '/mk/upload/seed/coldstart/life-01.jpg', 1, 0, '一食堂门口', '', '', 0, 82, 5,
    DATE_SUB(NOW(), INTERVAL 9 HOUR), DATE_SUB(NOW(), INTERVAL 9 HOUR), DATE_SUB(NOW(), INTERVAL 9 HOUR)
  UNION ALL SELECT 688, @u2, 5, '奶油色折叠晴雨伞 黑胶防晒',
    '晴雨两用，黑胶涂层遮阳挺给力，收起来很轻便。宿舍多出一把伞，下雨天救急或通勤用都很合适。',
    18.00, 39.00, 3, '/mk/upload/seed/coldstart/life-02.jpg', 1, 0, '教学楼A栋门口', '', '', 0, 53, 3,
    DATE_SUB(NOW(), INTERVAL 46 HOUR), DATE_SUB(NOW(), INTERVAL 46 HOUR), DATE_SUB(NOW(), INTERVAL 46 HOUR)
  UNION ALL SELECT 688, @u8, 5, '大容量双肩电脑包 浅灰 15.6寸',
    '帆布材质耐脏耐磨，内衬有独立电脑隔层，装 15.6 寸游戏本没问题。拉链顺滑无破损，背带很厚实。',
    42.00, 108.00, 2, '/mk/upload/seed/coldstart/life-03.jpg', 1, 0, '男生4栋楼下', '', '', 0, 96, 7,
    DATE_SUB(NOW(), INTERVAL 74 HOUR), DATE_SUB(NOW(), INTERVAL 74 HOUR), DATE_SUB(NOW(), INTERVAL 74 HOUR)
  UNION ALL SELECT 688, @u5, 5, '瑜伽垫 加厚防滑 莫兰迪绿',
    '回弹好不硌膝盖，配一根黑色弹性收纳绑带，平时在宿舍铺开做拉伸挺舒服的。已擦干净，操场或宿舍区自提。',
    25.00, 59.00, 3, '/mk/upload/seed/coldstart/life-04.jpg', 1, 0, '田径场主席台', '', '', 0, 71, 4,
    DATE_SUB(NOW(), INTERVAL 122 HOUR), DATE_SUB(NOW(), INTERVAL 122 HOUR), DATE_SUB(NOW(), INTERVAL 122 HOUR)

  -- 其他 (4)
  UNION ALL SELECT 688, @u5, 10, '羽毛球拍一对 送拍包和半桶球',
    '平时课余和室友打球用的，两支拍子线都没断，漆面一点小磕碰不影响打感。送拉链拍包和半桶羽毛球，直接开打。',
    60.00, 138.00, 3, '/mk/upload/seed/coldstart/other-01.jpg', 1, 0, '体育馆门口', '', '', 0, 152, 13,
    DATE_SUB(NOW(), INTERVAL 3 HOUR), DATE_SUB(NOW(), INTERVAL 3 HOUR), DATE_SUB(NOW(), INTERVAL 3 HOUR)
  UNION ALL SELECT 688, @u9, 10, '尤克里里 23寸 初学者款带琴包',
    '木纹很好看，音准不错，买来弹了几次一直没坚持下来。送加厚米白色琴包，想学乐器的同学低价拿去练手。',
    95.00, 229.00, 2, '/mk/upload/seed/coldstart/other-02.jpg', 1, 0, '活动中心门口', '', '', 0, 186, 15,
    DATE_SUB(NOW(), INTERVAL 39 HOUR), DATE_SUB(NOW(), INTERVAL 39 HOUR), DATE_SUB(NOW(), INTERVAL 39 HOUR)
  UNION ALL SELECT 688, @u2, 10, '20寸万向轮行李箱 奶白色',
    '可直接登机尺寸，轮子顺滑安静，拉杆不卡顿，外观干净没有乱贴贴纸。毕业前换大箱子，这个诚心出。',
    85.00, 199.00, 3, '/mk/upload/seed/coldstart/other-03.jpg', 1, 0, '学校南门', '', '', 0, 141, 11,
    DATE_SUB(NOW(), INTERVAL 96 HOUR), DATE_SUB(NOW(), INTERVAL 96 HOUR), DATE_SUB(NOW(), INTERVAL 96 HOUR)
  UNION ALL SELECT 688, @u10, 10, '拍立得夹子串灯+空白小相框',
    '暖白色星星串灯带透明小夹子，送一叠空白奶油小相框，布置宿舍床头特别有氛围。价格好商量，也可换小零食～',
    0.00, NULL, 1, '/mk/upload/seed/coldstart/other-04.jpg', 1, 0, '女生2栋楼下', '', '', 0, 89, 8,
    DATE_SUB(NOW(), INTERVAL 135 HOUR), DATE_SUB(NOW(), INTERVAL 135 HOUR), DATE_SUB(NOW(), INTERVAL 135 HOUR)

  -- 服务 (3)
  UNION ALL SELECT 688, @u9, 25, '校园约拍 毕业照/写真/活动跟拍',
    '微单 35mm 定焦拍摄，擅长日系清新和自然光人像，可拍个人写真、闺蜜照、社团活动记录。全底片简修，精修 9 张，校内时间查看联系方式预约。',
    60.00, NULL, 1, '/mk/upload/seed/coldstart/service-01.jpg', 1, 0, '校内自选景点', '', '', 0, 168, 14,
    DATE_SUB(NOW(), INTERVAL 16 HOUR), DATE_SUB(NOW(), INTERVAL 16 HOUR), DATE_SUB(NOW(), INTERVAL 16 HOUR)
  UNION ALL SELECT 688, @u9, 25, '海报/修图/证件照精修 当天出',
    '社团活动海报、课程展示图、证件照换底色和自然精修都能接，响应快当天可交稿，改到满意为止。按难易度收费。',
    15.00, NULL, 1, '/mk/upload/seed/coldstart/service-02.jpg', 1, 0, '线上交付', '', '', 0, 107, 9,
    DATE_SUB(NOW(), INTERVAL 49 HOUR), DATE_SUB(NOW(), INTERVAL 49 HOUR), DATE_SUB(NOW(), INTERVAL 49 HOUR)
  UNION ALL SELECT 688, @u7, 25, '四六级/考研英语作文批改辅导',
    '已高分过六级和考研英语，帮看作文结构、高级句型替换和常见语法扣分点，附详细批注建议。具体篇数和时间面议。',
    0.00, NULL, 1, '/mk/upload/seed/coldstart/service-03.jpg', 1, 0, '线上/图书馆', '', '', 0, 124, 11,
    DATE_SUB(NOW(), INTERVAL 81 HOUR), DATE_SUB(NOW(), INTERVAL 81 HOUR), DATE_SUB(NOW(), INTERVAL 81 HOUR)

  -- 跑腿 (2)
  UNION ALL SELECT 688, @u1, 26, '代打印资料 彩色/黑白送到楼下',
    '平时课余顺路打印，复习提纲、实验报告、论文初稿都行，装订整齐送到寝室楼下，量大可小刀，点击查看联系方式沟通页数。',
    5.00, NULL, 1, '/mk/upload/seed/coldstart/errand-01.jpg', 1, 0, '全校宿舍楼下', '', '', 0, 92, 6,
    DATE_SUB(NOW(), INTERVAL 29 HOUR), DATE_SUB(NOW(), INTERVAL 29 HOUR), DATE_SUB(NOW(), INTERVAL 29 HOUR)
  UNION ALL SELECT 688, @u8, 26, '校园代寄大件/行李箱搬运帮手',
    '有折叠小推车，毕业季或周末搬寝室、寄大件包裹都可以找我帮忙，力气大稳妥，按趟和楼层商量。',
    15.00, NULL, 1, '/mk/upload/seed/coldstart/errand-02.jpg', 1, 0, '菜鸟驿站/各公寓楼', '', '', 0, 84, 5,
    DATE_SUB(NOW(), INTERVAL 108 HOUR), DATE_SUB(NOW(), INTERVAL 108 HOUR), DATE_SUB(NOW(), INTERVAL 108 HOUR)
) AS seed_p
WHERE NOT EXISTS (
  SELECT 1 FROM ct_product p
  WHERE p.school_id = seed_p.school_id
    AND p.seller_id = seed_p.seller_id
    AND p.title = seed_p.title
);

-- 补齐 ct_product_image（与 cover_url 一一对应）
INSERT INTO ct_product_image (product_id, url, sort)
SELECT p.id, p.cover_url, 0
FROM ct_product p
JOIN ct_user u ON u.id = p.seller_id
WHERE u.openid LIKE 'coldstart_px_%'
  AND p.cover_url LIKE '/mk/upload/seed/coldstart/%'
  AND NOT EXISTS (
    SELECT 1 FROM ct_product_image img
    WHERE img.product_id = p.id AND img.url = p.cover_url
  );

-- ---------------------------------------------------------------------
-- 3. 找同学需求（14 条：8 条找物品 + 6 条找人帮忙/服务）
--    有效期 +14 ~ +30 天，确保线上「找同学」列表饱满鲜活
-- ---------------------------------------------------------------------
INSERT INTO ct_wanted (
  school_id, user_id, category_id, title,
  budget_min, budget_max, cond_level, delivery_type, description,
  contact_wechat, contact_qq, status, expire_time, view_count, contact_count, create_time
)
SELECT * FROM (
  -- 找物品 (8)
  SELECT 688 AS school_id, @u2 AS user_id, 4 AS category_id, '收二手高等数学下册（同济版）' AS title,
    10.00 AS budget_min, 20.00 AS budget_max, 3 AS cond_level, 0 AS delivery_type,
    '下学期要用，最好内页比较干净、不要有大段答案涂写，图书馆或教学楼面交。' AS description,
    '' AS contact_wechat, '' AS contact_qq, 0 AS status,
    DATE_ADD(NOW(), INTERVAL 20 DAY) AS expire_time, 42 AS view_count, 3 AS contact_count,
    DATE_SUB(NOW(), INTERVAL 3 HOUR) AS create_time
  UNION ALL SELECT 688, @u3, 10, '求购 20 寸行李箱 离校用',
    50.00, 90.00, 3, 0,
    '轮子顺滑、拉杆正常就行，外观有点小划痕无所谓，南门或宿舍区自提。',
    '', '', 0, DATE_ADD(NOW(), INTERVAL 18 DAY), 58, 4, DATE_SUB(NOW(), INTERVAL 9 HOUR)
  UNION ALL SELECT 688, @u4, 27, '收一台宿舍夹式小风扇',
    NULL, 25.00, 3, 0,
    '希望声音小一点、夹床架稳当，USB 供电款优先，有的同学联系我发成色。',
    '', '', 0, DATE_ADD(NOW(), INTERVAL 22 DAY), 35, 2, DATE_SUB(NOW(), INTERVAL 16 HOUR)
  UNION ALL SELECT 688, @u1, 10, '想收一把入门 23 寸尤克里里',
    60.00, 120.00, 2, 0,
    '想趁假期学着玩，带琴包更好，音准正常没有磕碰开裂就行，价格可谈。',
    '', '', 0, DATE_ADD(NOW(), INTERVAL 25 DAY), 67, 5, DATE_SUB(NOW(), INTERVAL 26 HOUR)
  UNION ALL SELECT 688, @u6, 1, '求购二手无线静音鼠标',
    NULL, NULL, 2, 0,
    '晚上在图书馆和宿舍用不想吵到室友，成色好带接收器，品牌不限，预算面议。',
    '', '', 0, DATE_ADD(NOW(), INTERVAL 16 DAY), 49, 3, DATE_SUB(NOW(), INTERVAL 38 HOUR)
  UNION ALL SELECT 688, @u10, 10, '求收拍立得相纸或空白小相框',
    NULL, 30.00, 1, 0,
    '想装饰宿舍照片墙，有闲置相纸或小夹子串灯的同学可以联系我打包收。',
    '', '', 0, DATE_ADD(NOW(), INTERVAL 21 DAY), 31, 1, DATE_SUB(NOW(), INTERVAL 54 HOUR)
  UNION ALL SELECT 688, @u7, 27, '收一张寝室遮光床帘（上铺用）',
    20.00, 40.00, 3, 0,
    '颜色素净一点最好（米白/灰蓝/浅绿都可以），希望已经洗干净，女生楼下交接。',
    '', '', 0, DATE_ADD(NOW(), INTERVAL 19 DAY), 44, 2, DATE_SUB(NOW(), INTERVAL 72 HOUR)
  UNION ALL SELECT 688, @u5, 10, '急收一对羽毛球拍（课余娱乐用）',
    30.00, 70.00, 3, 0,
    '下周体育课要用到，要求不断线、手感正常，有拍包或旧球更好，随时可以去拿。',
    '', '', 0, DATE_ADD(NOW(), INTERVAL 14 DAY), 73, 6, DATE_SUB(NOW(), INTERVAL 95 HOUR)

  -- 找人帮忙 / 服务 (6)
  UNION ALL SELECT 688, @u8, 25, '找同学帮忙美化答辩 PPT（约 15 页）',
    40.00, 80.00, NULL, 0,
    '下周小组汇报，文字内容已经整理好了，主要想重新排版配色显得专业一点，联系我发样稿看风格。',
    '', '', 0, DATE_ADD(NOW(), INTERVAL 15 DAY), 86, 5, DATE_SUB(NOW(), INTERVAL 6 HOUR)
  UNION ALL SELECT 688, @u2, 25, '社团招新 1 分钟短视频剪辑',
    50.00, 100.00, NULL, 0,
    '素材都拍好了，想要节奏轻快一点、加字幕和转场效果，两天内出初稿，熟悉剪映或 PR 优先。',
    '', '', 0, DATE_ADD(NOW(), INTERVAL 17 DAY), 79, 4, DATE_SUB(NOW(), INTERVAL 21 HOUR)
  UNION ALL SELECT 688, @u3, 25, '期末复习求助高数/线代答疑',
    NULL, NULL, NULL, 0,
    '有几个积分和矩阵证明一直没搞懂，想找成绩好的同学周末在图书馆讲一两个小时，可请奶茶或按小时付酬劳，面议。',
    '', '', 0, DATE_ADD(NOW(), INTERVAL 24 DAY), 94, 7, DATE_SUB(NOW(), INTERVAL 33 HOUR)
  UNION ALL SELECT 688, @u10, 26, '周五下午帮忙搬两个大快递到 6 栋',
    10.00, 20.00, NULL, 0,
    '大概两箱书和衣物，比较沉一个人拎不动，从菜鸟驿站送到 6 栋楼下，有小推车的同学更好！',
    '', '', 0, DATE_ADD(NOW(), INTERVAL 14 DAY), 52, 3, DATE_SUB(NOW(), INTERVAL 45 HOUR)
  UNION ALL SELECT 688, @u6, 25, '找校园摄影拍一组个人日常写真',
    NULL, 120.00, NULL, 0,
    '想趁天气好在操场和教学楼附近拍一套清新风格照片，底片全给、精修 9 张左右，联系我约时间。',
    '', '', 0, DATE_ADD(NOW(), INTERVAL 28 DAY), 112, 8, DATE_SUB(NOW(), INTERVAL 66 HOUR)
  UNION ALL SELECT 688, @u9, 25, '帮忙精修几张简历证件照',
    10.00, 25.00, NULL, 0,
    '一共 3 张，需求是换白底蓝底、调整光线和去掉一点瑕疵，保持自然本人感，最好当天晚上能出图。',
    '', '', 0, DATE_ADD(NOW(), INTERVAL 20 DAY), 47, 2, DATE_SUB(NOW(), INTERVAL 88 HOUR)
) AS seed_w
WHERE NOT EXISTS (
  SELECT 1 FROM ct_wanted w
  WHERE w.school_id = seed_w.school_id
    AND w.user_id = seed_w.user_id
    AND w.title = seed_w.title
);
