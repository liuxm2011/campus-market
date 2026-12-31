# 假数据总登记表（单一真相源）

> **强制规则**：以后任何**新增、修改或统一删除**假数据（种子/演示/测试用户、商品、图片、需求），都必须**先更新本表**，再编写并执行对应的数据库 SQL，最后在本表回填实际 ID、状态与日期。严禁绕过本表直接操作数据库中的假数据。

## 一、批次总览（截至 2026-12-31 线上核对）

| 批次 ID | 学校 (`school_id`) | `openid` 前缀 | 假用户 | 假商品 | 假需求 | 图片位置 | 当前状态 |
| --- | --- | --- | ---: | ---: | ---: | --- | --- |
| `coldstart_px` | 萍乡学院 (`688`) | `coldstart_px_` | 10 | 36 | 14 | `/opt/campus-market/data/upload/seed/coldstart/`（46 张 JPG） | `active`（已上线） |
| `mock_px` | 萍乡学院 (`688`) | `mock_px_` | 5 | 11 | 3 | `/mk/upload/2026/11/17/px_*_20261117.jpg` | `active`（已删 3 条交友/捞人，剩余需求已过期） |
| `mock_openid` | 北京大学 (`1`) | `mock_openid_` | 10 | 15 | 10 | `images.unsplash.com` 外链 | `active`（需求已过期） |
| **合计** | — | — | **25** | **62** | **27** | — | — |

> 注：以上均通过线上 `ct_user.openid` 前缀与 `ct_product`/`ct_wanted` 关联核实；真实微信用户（`openid` 为 `oKZBb7...`）及已注销用户（`del_...`）**不在本表内**，统一删除假数据时严禁误删。

---

## 二、标准操作流程

### 1. 新增假数据
1. 在「批次总览」新增批次行（或归入已有批次），并在第三～五节先登记待新增的用户、商品、需求（`id` 先填 `待回填`，状态填 `pending_insert`）。
2. 在 `sql/` 下编写**幂等** SQL 脚本（按 `openid` / `(school_id, seller_id, title)` 判重，严禁硬编码真实手机号/微信/QQ）。
3. 如有图片，先压缩上传至 `/opt/campus-market/data/upload/seed/<批次名>/` 并校验公网 `HTTP 200 image/jpeg`。
4. 执行 SQL 后，查询实际自增 ID 并回填到本表，将状态改为 `active`。

### 2. 统一删除假数据（按批次或全量）
1. 先在本表把目标批次或行的「状态」改为 `pending_delete` 并注明原因与日期。
2. 先用 `SELECT` 复核影响行数，再在事务中按顺序删除（**禁止删表 / 禁止误删真实用户**）：

```sql
-- 将 <PREFIX> 替换为目标批次前缀（如 'coldstart_px_%'、'mock_px_%'、'mock_openid_%'）
-- 1) 预览影响行数
SELECT 'ct_user', COUNT(*) FROM ct_user WHERE openid LIKE '<PREFIX>';
SELECT 'ct_product', COUNT(*) FROM ct_product p JOIN ct_user u ON u.id = p.seller_id WHERE u.openid LIKE '<PREFIX>';
SELECT 'ct_product_image', COUNT(*) FROM ct_product_image i JOIN ct_product p ON p.id = i.product_id JOIN ct_user u ON u.id = p.seller_id WHERE u.openid LIKE '<PREFIX>';
SELECT 'ct_wanted', COUNT(*) FROM ct_wanted w JOIN ct_user u ON u.id = w.user_id WHERE u.openid LIKE '<PREFIX>';

-- 2) 事务删除（确认数量与本表一致后执行）
START TRANSACTION;
DELETE i FROM ct_product_image i
  JOIN ct_product p ON p.id = i.product_id
  JOIN ct_user u ON u.id = p.seller_id
  WHERE u.openid LIKE '<PREFIX>';
DELETE p FROM ct_product p
  JOIN ct_user u ON u.id = p.seller_id
  WHERE u.openid LIKE '<PREFIX>';
DELETE w FROM ct_wanted w
  JOIN ct_user u ON u.id = w.user_id
  WHERE u.openid LIKE '<PREFIX>';
DELETE FROM ct_user WHERE openid LIKE '<PREFIX>';
COMMIT;
```

3. 若删除的是 `coldstart_px` 批次，同步清理服务器磁盘目录：
   `rm -rf /opt/campus-market/data/upload/seed/coldstart`
4. 执行完毕后在本表将对应记录状态改为 `deleted` 并注明日期与操作人/commit。

---

## 三、假用户登记表（25 条）

| `user_id` | 批次 | `school_id` | `openid` | 昵称 | 头像 | 商品数 | 需求数 | 状态 |
| ---: | --- | ---: | --- | --- | --- | ---: | ---: | --- |
| `9000145` | `coldstart_px` | 688 | `coldstart_px_01` | 阿橘在赶ddl | `/mk/upload/seed/coldstart/avatar-01.jpg` | 3 | 1 | `active` |
| `9000146` | `coldstart_px` | 688 | `coldstart_px_02` | 南风吹过操场 | `/mk/upload/seed/coldstart/avatar-02.jpg` | 3 | 2 | `active` |
| `9000147` | `coldstart_px` | 688 | `coldstart_px_03` | 小林不想早八 | `/mk/upload/seed/coldstart/avatar-03.jpg` | 2 | 2 | `active` |
| `9000148` | `coldstart_px` | 688 | `coldstart_px_04` | 冰美式加两份 | `/mk/upload/seed/coldstart/avatar-04.jpg` | 4 | 1 | `active` |
| `9000149` | `coldstart_px` | 688 | `coldstart_px_05` | 羽毛球小分队 | `/mk/upload/seed/coldstart/avatar-05.jpg` | 2 | 1 | `active` |
| `9000150` | `coldstart_px` | 688 | `coldstart_px_06` | 晚安月亮岛 | `/mk/upload/seed/coldstart/avatar-06.jpg` | 4 | 2 | `active` |
| `9000151` | `coldstart_px` | 688 | `coldstart_px_07` | 软糖与旧书店 | `/mk/upload/seed/coldstart/avatar-07.jpg` | 5 | 1 | `active` |
| `9000152` | `coldstart_px` | 688 | `coldstart_px_08` | 骑车去一食堂 | `/mk/upload/seed/coldstart/avatar-08.jpg` | 4 | 1 | `active` |
| `9000153` | `coldstart_px` | 688 | `coldstart_px_09` | 熬夜调色中 | `/mk/upload/seed/coldstart/avatar-09.jpg` | 4 | 1 | `active` |
| `9000154` | `coldstart_px` | 688 | `coldstart_px_10` | 橘子汽水 | `/mk/upload/seed/coldstart/avatar-10.jpg` | 5 | 2 | `active` |
| `9000101` | `mock_px` | 688 | `mock_px_001` | 小陈同学 | 空 | 3 | 1 | `active` |
| `9000102` | `mock_px` | 688 | `mock_px_002` | 萍乡阿俊 | 空 | 2 | 1 | `active` |
| `9000103` | `mock_px` | 688 | `mock_px_003` | 宿舍楼长 | 空 | 2 | 0 | `active` |
| `9000104` | `mock_px` | 688 | `mock_px_004` | 计算机小王 | 空 | 2 | 0 | `active` |
| `9000105` | `mock_px` | 688 | `mock_px_005` | 热心学姐 | 空 | 2 | 1 | `active` |
| `9000005` | `mock_openid` | 1 | `mock_openid_001` | 老李学长 | 空 | 2 | 0 | `active` |
| `9000006` | `mock_openid` | 1 | `mock_openid_002` | 小猫不吃鱼 | 空 | 1 | 1 | `active` |
| `9000007` | `mock_openid` | 1 | `mock_openid_003` | 保研er小王 | 空 | 1 | 1 | `active` |
| `9000008` | `mock_openid` | 1 | `mock_openid_004` | 北大小透明 | 空 | 2 | 1 | `active` |
| `9000009` | `mock_openid` | 1 | `mock_openid_005` | 代码搬运工 | 空 | 2 | 1 | `active` |
| `9000010` | `mock_openid` | 1 | `mock_openid_006` | 夕阳红 | 空 | 2 | 1 | `active` |
| `9000011` | `mock_openid` | 1 | `mock_openid_007` | 键盘手小周 | 空 | 1 | 0 | `active` |
| `9000012` | `mock_openid` | 1 | `mock_openid_008` | 羽毛球男孩 | 空 | 1 | 2 | `active` |
| `9000013` | `mock_openid` | 1 | `mock_openid_009` | 爱读书的猫 | 空 | 2 | 2 | `active` |
| `9000014` | `mock_openid` | 1 | `mock_openid_010` | 美妆小能手 | 空 | 1 | 1 | `active` |

---

## 四、假商品 / 服务登记表（63 条）

| `product_id` | 批次 | `school_id` | 发布者 `openid` | 分类 | 售价 | 标题 | 封面图 | 状态 |
| ---: | --- | ---: | --- | --- | ---: | --- | --- | --- |
| `88541` | `coldstart_px` | 688 | `coldstart_px_03` | 数码 (`1`) | 95.00 | 罗技 G304 无线鼠标 白色 | `/mk/upload/seed/coldstart/digital-01.jpg` | `active` |
| `88542` | `coldstart_px` | 688 | `coldstart_px_01` | 数码 (`1`) | 55.00 | 小米 20000mAh 充电宝 快充版 | `/mk/upload/seed/coldstart/digital-02.jpg` | `active` |
| `88543` | `coldstart_px` | 688 | `coldstart_px_06` | 数码 (`1`) | 75.00 | iPad 磁吸触控笔 几乎全新 | `/mk/upload/seed/coldstart/digital-03.jpg` | `active` |
| `88544` | `coldstart_px` | 688 | `coldstart_px_04` | 数码 (`1`) | 48.00 | Type-C 七合一扩展坞 铝合金 | `/mk/upload/seed/coldstart/digital-04.jpg` | `active` |
| `88545` | `coldstart_px` | 688 | `coldstart_px_08` | 数码 (`1`) | 38.00 | 笔记本铝合金散热支架 可折叠 | `/mk/upload/seed/coldstart/digital-05.jpg` | `active` |
| `88546` | `coldstart_px` | 688 | `coldstart_px_09` | 数码 (`1`) | 65.00 | 漫步者桌面小音箱 一对 | `/mk/upload/seed/coldstart/digital-06.jpg` | `active` |
| `88547` | `coldstart_px` | 688 | `coldstart_px_03` | 数码 (`1`) | 50.00 | 65W 氮化镓充电头+编织数据线 | `/mk/upload/seed/coldstart/digital-07.jpg` | `active` |
| `88548` | `coldstart_px` | 688 | `coldstart_px_07` | 图书 (`4`) | 20.00 | 高等数学上下册 同济版 | `/mk/upload/seed/coldstart/book-01.jpg` | `active` |
| `88549` | `coldstart_px` | 688 | `coldstart_px_04` | 图书 (`4`) | 18.00 | 考研英语词汇书+手写空白笔记 | `/mk/upload/seed/coldstart/book-02.jpg` | `active` |
| `88550` | `coldstart_px` | 688 | `coldstart_px_01` | 图书 (`4`) | 45.00 | 计算机核心技术+算法参考书 3本 | `/mk/upload/seed/coldstart/book-03.jpg` | `active` |
| `88551` | `coldstart_px` | 688 | `coldstart_px_06` | 图书 (`4`) | 12.00 | 计算机二级 Office 题库 干净无写 | `/mk/upload/seed/coldstart/book-04.jpg` | `active` |
| `88552` | `coldstart_px` | 688 | `coldstart_px_07` | 图书 (`4`) | 28.00 | 课外文学小说三本 打包出 | `/mk/upload/seed/coldstart/book-05.jpg` | `active` |
| `88553` | `coldstart_px` | 688 | `coldstart_px_02` | 图书 (`4`) | 16.00 | 大学物理+线性代数 辅导练习册 | `/mk/upload/seed/coldstart/book-06.jpg` | `active` |
| `88554` | `coldstart_px` | 688 | `coldstart_px_10` | 宿舍好物 (`27`) | 22.00 | 床上小书桌 可折叠带杯托 | `/mk/upload/seed/coldstart/dorm-01.jpg` | `active` |
| `88555` | `coldstart_px` | 688 | `coldstart_px_06` | 宿舍好物 (`27`) | 30.00 | 宿舍遮光床帘 蓝灰色 1.9m | `/mk/upload/seed/coldstart/dorm-02.jpg` | `active` |
| `88556` | `coldstart_px` | 688 | `coldstart_px_10` | 宿舍好物 (`27`) | 15.00 | 透明桌面收纳盒 三层抽屉式 | `/mk/upload/seed/coldstart/dorm-03.jpg` | `active` |
| `88557` | `coldstart_px` | 688 | `coldstart_px_08` | 宿舍好物 (`27`) | 18.00 | 宿舍小电风扇 USB 夹式静音 | `/mk/upload/seed/coldstart/dorm-04.jpg` | `active` |
| `88558` | `coldstart_px` | 688 | `coldstart_px_07` | 宿舍好物 (`27`) | 35.00 | 全身穿衣镜 简约白框 离校出 | `/mk/upload/seed/coldstart/dorm-05.jpg` | `active` |
| `88559` | `coldstart_px` | 688 | `coldstart_px_10` | 美妆 (`9`) | 28.00 | 氨基酸洗面奶 全新未拆封 | `/mk/upload/seed/coldstart/beauty-01.jpg` | `active` |
| `88560` | `coldstart_px` | 688 | `coldstart_px_06` | 美妆 (`9`) | 32.00 | 哑光九色眼影盘 仅试色一次 | `/mk/upload/seed/coldstart/beauty-02.jpg` | `active` |
| `88561` | `coldstart_px` | 688 | `coldstart_px_07` | 美妆 (`9`) | 65.00 | 淡香木质调香水 剩八成多 | `/mk/upload/seed/coldstart/beauty-03.jpg` | `active` |
| `88562` | `coldstart_px` | 688 | `coldstart_px_10` | 美妆 (`9`) | 48.00 | 卷发棒 32mm 负离子恒温 | `/mk/upload/seed/coldstart/beauty-04.jpg` | `active` |
| `88563` | `coldstart_px` | 688 | `coldstart_px_04` | 美妆 (`9`) | 30.00 | 补水保湿面膜 未开封 10片装 | `/mk/upload/seed/coldstart/beauty-05.jpg` | `active` |
| `88564` | `coldstart_px` | 688 | `coldstart_px_04` | 生活 (`5`) | 35.00 | 奶白保温杯 480ml 几乎全新 | `/mk/upload/seed/coldstart/life-01.jpg` | `active` |
| `88565` | `coldstart_px` | 688 | `coldstart_px_02` | 生活 (`5`) | 18.00 | 奶油色折叠晴雨伞 黑胶防晒 | `/mk/upload/seed/coldstart/life-02.jpg` | `active` |
| `88566` | `coldstart_px` | 688 | `coldstart_px_08` | 生活 (`5`) | 42.00 | 大容量双肩电脑包 浅灰 15.6寸 | `/mk/upload/seed/coldstart/life-03.jpg` | `active` |
| `88567` | `coldstart_px` | 688 | `coldstart_px_05` | 生活 (`5`) | 25.00 | 瑜伽垫 加厚防滑 莫兰迪绿 | `/mk/upload/seed/coldstart/life-04.jpg` | `active` |
| `88568` | `coldstart_px` | 688 | `coldstart_px_05` | 其他 (`10`) | 60.00 | 羽毛球拍一对 送拍包和半桶球 | `/mk/upload/seed/coldstart/other-01.jpg` | `active` |
| `88569` | `coldstart_px` | 688 | `coldstart_px_09` | 其他 (`10`) | 95.00 | 尤克里里 23寸 初学者款带琴包 | `/mk/upload/seed/coldstart/other-02.jpg` | `active` |
| `88570` | `coldstart_px` | 688 | `coldstart_px_02` | 其他 (`10`) | 85.00 | 20寸万向轮行李箱 奶白色 | `/mk/upload/seed/coldstart/other-03.jpg` | `active` |
| `88571` | `coldstart_px` | 688 | `coldstart_px_10` | 其他 (`10`) | 0.00 | 拍立得夹子串灯+空白小相框 | `/mk/upload/seed/coldstart/other-04.jpg` | `active` |
| `88572` | `coldstart_px` | 688 | `coldstart_px_09` | 服务 (`25`) | 60.00 | 校园约拍 毕业照/写真/活动跟拍 | `/mk/upload/seed/coldstart/service-01.jpg` | `active` |
| `88573` | `coldstart_px` | 688 | `coldstart_px_09` | 服务 (`25`) | 15.00 | 海报/修图/证件照精修 当天出 | `/mk/upload/seed/coldstart/service-02.jpg` | `active` |
| `88574` | `coldstart_px` | 688 | `coldstart_px_07` | 服务 (`25`) | 0.00 | 四六级/考研英语作文批改辅导 | `/mk/upload/seed/coldstart/service-03.jpg` | `active` |
| `88575` | `coldstart_px` | 688 | `coldstart_px_01` | 跑腿 (`26`) | 5.00 | 代打印资料 彩色/黑白送到楼下 | `/mk/upload/seed/coldstart/errand-01.jpg` | `active` |
| `88576` | `coldstart_px` | 688 | `coldstart_px_08` | 跑腿 (`26`) | 15.00 | 校园代寄大件/行李箱搬运帮手 | `/mk/upload/seed/coldstart/errand-02.jpg` | `active` |
| `88501` | `mock_px` | 688 | `mock_px_001` | 跑腿 (`26`) | 5.00 | 帮带饭 一食堂/二食堂都行 | `/mk/upload/2026/11/17/px_meal_20261117.jpg` | `active` |
| `88502` | `mock_px` | 688 | `mock_px_002` | 跑腿 (`26`) | 3.00 | 代取快递 菜鸟驿站 | `/mk/upload/2026/11/17/px_parcel_20261117.jpg` | `active` |
| `88503` | `mock_px` | 688 | `mock_px_003` | 服务 (`25`) | 50.00 | 代做PPT 课件/汇报/竞赛 | `/mk/upload/2026/11/17/px_ppt_20261117.jpg` | `active` |
| `88504` | `mock_px` | 688 | `mock_px_004` | 服务 (`25`) | 80.00 | 视频剪辑 活动/社团/个人 Vlog | `/mk/upload/2026/11/17/px_video_20261117.jpg` | `active` |
| `88505` | `mock_px` | 688 | `mock_px_005` | 服务 (`25`) | 5.00 | 代跑校园跑 每天打卡 | `/mk/upload/2026/11/17/px_run_20261117.jpg` | `active` |
| `88506` | `mock_px` | 688 | `mock_px_002` | 服务 (`25`) | 5.00 | 帮美女室友找对象 | `/mk/upload/2026/11/17/px_intro_20261117.jpg` | `deleted`（2026-12-31 审核合规） |
| `88511` | `mock_px` | 688 | `mock_px_001` | 数码 (`1`) | 45.00 | 无线蓝牙耳机 九成新 | `/mk/upload/2026/11/17/px_earbuds_20261117.jpg` | `active` |
| `88512` | `mock_px` | 688 | `mock_px_002` | 图书 (`4`) | 15.00 | 英语四级真题 2025版 | `/mk/upload/2026/11/17/px_book_20261117.jpg` | `active` |
| `88513` | `mock_px` | 688 | `mock_px_003` | 生活 (`5`) | 25.00 | 宿舍台灯 护眼 LED | `/mk/upload/2026/11/17/px_lamp_20261117.jpg` | `active` |
| `88514` | `mock_px` | 688 | `mock_px_004` | 美妆 (`9`) | 55.00 | 口红 全新未拆封 | `/mk/upload/2026/11/17/px_lipstick_20261117.jpg` | `active` |
| `88515` | `mock_px` | 688 | `mock_px_005` | 宿舍好物 (`27`) | 45.00 | 宿舍静音无线键盘 | `/mk/upload/2026/11/17/px_keyboard_20261117.jpg` | `active` |
| `88516` | `mock_px` | 688 | `mock_px_001` | 其他 (`10`) | 60.00 | 白色简约手表 全新 | `/mk/upload/2026/11/17/px_watch_20261117.jpg` | `active` |
| `88006` | `mock_openid` | 1 | `mock_openid_001` | 数码 (`1`) | 3200.00 | iPad Air 5 256G 星光色 九成新 | Unsplash 外链 | `active` |
| `88007` | `mock_openid` | 1 | `mock_openid_009` | 图书 (`4`) | 35.00 | 同济大学 高等数学 第七版 上下册 九成新 | Unsplash 外链 | `active` |
| `88008` | `mock_openid` | 1 | `mock_openid_003` | 图书 (`4`) | 50.00 | 2025考研政治全套（肖秀荣+徐涛） | Unsplash 外链 | `active` |
| `88009` | `mock_openid` | 1 | `mock_openid_002` | 数码 (`1`) | 1200.00 | 索尼 WH-1000XM4 无线降噪耳机 黑色 | Unsplash 外链 | `active` |
| `88010` | `mock_openid` | 1 | `mock_openid_004` | 生活 (`5`) | 80.00 | 小米米家电动牙刷 T500 全新未拆封 | Unsplash 外链 | `active` |
| `88011` | `mock_openid` | 1 | `mock_openid_005` | 图书 (`4`) | 120.00 | LAMY 狩猎者钢笔 EF尖 磨砂黑 | Unsplash 外链 | `active` |
| `88012` | `mock_openid` | 1 | `mock_openid_007` | 其他 (`10`) | 500.00 | 卡马 D1C 初学民谣吉他 原木色 | Unsplash 外链 | `active` |
| `88013` | `mock_openid` | 1 | `mock_openid_008` | 其他 (`10`) | 850.00 | 尤尼克斯天斧99 Pro 4U G5 30磅 | Unsplash 外链 | `active` |
| `88014` | `mock_openid` | 1 | `mock_openid_006` | 其他 (`10`) | 150.00 | 优衣库 无缝羽绒大衣 男 M码 黑色 | Unsplash 外链 | `active` |
| `88015` | `mock_openid` | 1 | `mock_openid_010` | 美妆 (`9`) | 1200.00 | SK-II 神仙水 230ml 全新未拆封 | Unsplash 外链 | `active` |
| `88016` | `mock_openid` | 1 | `mock_openid_009` | 数码 (`1`) | 450.00 | Kindle Paperwhite 11代 8G 雾蓝 | Unsplash 外链 | `active` |
| `88017` | `mock_openid` | 1 | `mock_openid_006` | 图书 (`4`) | 35.00 | 现代汉语词典 第7版 精装 九成新 | Unsplash 外链 | `active` |
| `88018` | `mock_openid` | 1 | `mock_openid_001` | 生活 (`5`) | 800.00 | 大行 K3 折叠自行车 14寸 | Unsplash 外链 | `active` |
| `88019` | `mock_openid` | 1 | `mock_openid_005` | 数码 (`1`) | 350.00 | 罗技 MX Master 3S 无线鼠标 石墨黑 | Unsplash 外链 | `active` |
| `88020` | `mock_openid` | 1 | `mock_openid_004` | 其他 (`10`) | 40.00 | Keep 加厚瑜伽垫 10mm 薄荷绿 | Unsplash 外链 | `active` |

---

## 五、假需求（`ct_wanted`）登记表（29 条）

| `wanted_id` | 批次 | `school_id` | 发布者 `openid` | 分类 | 预算区间 | 过期时间 | 标题 | 状态 |
| ---: | --- | ---: | --- | --- | --- | --- | --- | --- |
| `108` | `coldstart_px` | 688 | `coldstart_px_02` | 图书 (`4`) | 10–20 | 2027-01-20 | 收二手高等数学下册（同济版） | `active` |
| `109` | `coldstart_px` | 688 | `coldstart_px_03` | 其他 (`10`) | 50–90 | 2027-01-18 | 求购 20 寸行李箱 离校用 | `active` |
| `110` | `coldstart_px` | 688 | `coldstart_px_04` | 宿舍好物 (`27`) | 25 内 | 2027-01-22 | 收一台宿舍夹式小风扇 | `active` |
| `111` | `coldstart_px` | 688 | `coldstart_px_01` | 其他 (`10`) | 60–120 | 2027-01-25 | 想收一把入门 23 寸尤克里里 | `active` |
| `112` | `coldstart_px` | 688 | `coldstart_px_06` | 数码 (`1`) | 面议 | 2027-01-16 | 求购二手无线静音鼠标 | `active` |
| `113` | `coldstart_px` | 688 | `coldstart_px_10` | 其他 (`10`) | 30 内 | 2027-01-21 | 求收拍立得相纸或空白小相框 | `active` |
| `114` | `coldstart_px` | 688 | `coldstart_px_07` | 宿舍好物 (`27`) | 20–40 | 2027-01-19 | 收一张寝室遮光床帘（上铺用） | `active` |
| `115` | `coldstart_px` | 688 | `coldstart_px_05` | 其他 (`10`) | 30–70 | 2027-01-14 | 急收一对羽毛球拍（课余娱乐用） | `active` |
| `116` | `coldstart_px` | 688 | `coldstart_px_08` | 服务 (`25`) | 40–80 | 2027-01-15 | 找同学帮忙美化答辩 PPT（约 15 页） | `active` |
| `117` | `coldstart_px` | 688 | `coldstart_px_02` | 服务 (`25`) | 50–100 | 2027-01-17 | 社团招新 1 分钟短视频剪辑 | `active` |
| `118` | `coldstart_px` | 688 | `coldstart_px_03` | 服务 (`25`) | 面议 | 2027-01-24 | 期末复习求助高数/线代答疑 | `active` |
| `119` | `coldstart_px` | 688 | `coldstart_px_10` | 跑腿 (`26`) | 10–20 | 2027-01-14 | 周五下午帮忙搬两个大快递到 6 栋 | `active` |
| `120` | `coldstart_px` | 688 | `coldstart_px_06` | 服务 (`25`) | 120 内 | 2027-01-28 | 找校园摄影拍一组个人日常写真 | `active` |
| `121` | `coldstart_px` | 688 | `coldstart_px_09` | 服务 (`25`) | 10–25 | 2027-01-20 | 帮忙精修几张简历证件照 | `active` |
| `100` | `mock_px` | 688 | `mock_px_001` | 跑腿 (`26`) | 8–15 | 2026-12-02 | 求带饭 中午不想下楼 | `active`（已过期） |
| `101` | `mock_px` | 688 | `mock_px_002` | 服务 (`25`) | 30–50 | 2026-12-02 | 求代课 明天上午一二节 | `active`（已过期） |
| `102` | `mock_px` | 688 | `mock_px_003` | 服务 (`25`) | 0–99 | 2026-12-02 | 给闺蜜找对象 性格超好 | `deleted`（2026-12-31 审核合规） |
| `103` | `mock_px` | 688 | `mock_px_004` | 服务 (`25`) | 0–10 | 2026-12-02 | 捞人 昨天图书馆三楼白T男生 | `deleted`（2026-12-31 审核合规） |
| `104` | `mock_px` | 688 | `mock_px_005` | 服务 (`25`) | 50–100 | 2026-12-02 | 求家教 辅导高等数学 | `active`（已过期） |
| `6` | `mock_openid` | 1 | `mock_openid_008` | 数码 (`1`) | 1500–2200 | 2026-11-11 | 求购 iPad mini 6 或 7 | `active`（已过期） |
| `7` | `mock_openid` | 1 | `mock_openid_009` | 图书 (`4`) | 40 内 | 2026-11-11 | 收 高等数学 同济七版 上下册 | `active`（已过期） |
| `8` | `mock_openid` | 1 | `mock_openid_005` | 数码 (`1`) | 300–600 | 2026-11-11 | 求购机械键盘 樱桃红轴 | `active`（已过期） |
| `9` | `mock_openid` | 1 | `mock_openid_008` | 其他 (`10`) | 300–700 | 2026-11-11 | 求购羽毛球拍 尤尼克斯或李宁 | `active`（已过期） |
| `10` | `mock_openid` | 1 | `mock_openid_003` | 图书 (`4`) | 50 内 | 2026-11-11 | 收 2025考研数学真题解析 | `active`（已过期） |
| `11` | `mock_openid` | 1 | `mock_openid_002` | 其他 (`10`) | 300–800 | 2026-11-11 | 求购入门民谣吉他 | `active`（已过期） |
| `12` | `mock_openid` | 1 | `mock_openid_004` | 生活 (`5`) | 20 内 | 2026-11-11 | 求购折叠雨伞 | `active`（已过期） |
| `13` | `mock_openid` | 1 | `mock_openid_010` | 美妆 (`9`) | 80 内 | 2026-11-11 | 求购口红 3CE 909 或 909S | `active`（已过期） |
| `14` | `mock_openid` | 1 | `mock_openid_009` | 图书 (`4`) | 100–250 | 2026-11-11 | 求购 鲁迅全集 人民文学出版社 | `active`（已过期） |
| `15` | `mock_openid` | 1 | `mock_openid_006` | 其他 (`10`) | 500–1200 | 2026-11-11 | 收一件 北面 或 始祖鸟 冲锋衣 | `active`（已过期） |

---

## 六、变更记录

| 日期 | 批次 | 操作 | 说明 |
| --- | --- | --- | --- |
| 2026-12-31 | 全量 | 建表登记 | 盘点并登记线上全部 3 批假数据（25 位假用户、63 件假商品/服务、29 条假需求） |
| 2026-12-31 | `mock_px` | 删除 3 条 | 微信审核合规（方案 A）：先改表为 `pending_delete`，再事务删除商品 `88506`（含图 `78`）及需求 `102`/`103`，已核对线上含「找对象/捞人/私信」记录归零 |
| 2026-12-31 | `coldstart_px` | 文案更新 | 替换 6 条冷启动描述中的「私信」字样为「联系我 / 查看联系方式」，同步更新 `sql/seed_pingxiang_coldstart_20261231.sql` |
