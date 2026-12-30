# 校园集市 campus-market · 数据库设计说明书 v1.2

| 项 | 内容 |
| --- | --- |
| 版本 | v1.2（2026-10-28，纯信息撮合改造）；v1.1 → v1.2 变更见下表 |
| 数据库 | MySQL **8.0.27**（容器 `mk-mysql`），库 `campus_market`，账号 `mk` |
| 字符集 | `utf8mb4` / `utf8mb4_0900_ai_ci`（全部 18 张表一致，已核验） |
| 引擎 | InnoDB（18/18） |
| 交付脚本 | `sql/schema.sql`（建表，幂等）、`sql/data.sql`（初始化，幂等）、`sql/migrate/`（增量） |
| 交付态 | **18 表 / 62 个索引对象（18 主键 + 44 二级）/ 3 个 CHECK 约束 / 31 条参数**；生产库执行 Flyway **V9** 后达到该口径 |
| 上游文档 | `01_需求规格说明书` §6 §7 §9 §10、`03_系统架构设计说明书` §8 |

**v1.2 变更（纯信息撮合改造，共 1 项结构变更 + 1 项数据回填）**

| 变更 | 内容 | 脚本 |
| --- | --- | --- |
| 删除 7 张交易表 | `ct_order` / `ct_order_log` / `ct_order_proof` / `ct_payment` / `ct_refund` / `ct_settlement` / `ct_user_wallet`：平台不再经手资金，订单/支付/退款/结算/收款授权整体下线 | `V9__remove_trade_domain.sql` |
| 数据回填与清理 | 商品 `status=2（交易中）` → `1（已下架）`；`ct_contact_view` 仅清 `biz_type='ORDER'` 历史留痕（求购保留）；删除 `mk.fee.* / mk.order.* / mk.refund.* / mk.settle.* / mk.pay.*` 配置键；重写 `SCHOOL_ADMIN` / `CS` / `FINANCE` 角色权限码 | 同上 |

表数量 24 → **18**，索引对象 84 → **62**，CHECK 约束 7 → **3**，参数 42 → **31**。
v1.1 引入的 `ct_user` 三列（`alert_enabled` / `agreement_version` / `agreement_time`）与 `ct_config` 的协议/限额类键均保留，未在本轮改动。

> V9 会 `DROP TABLE` 删除历史订单等数据，执行前**必须先做全库备份**（`mysqldump`，见 §11）。

---

## 1. 设计目标与硬约束

| 约束 | 实测/取值 | 对设计的影响 |
| --- | --- | --- |
| 实例规格 | 2 vCPU / 3.5 GB，MySQL 与后端同机 | 不能靠加索引换性能，索引要能省掉 filesort 与临时表 |
| buffer_pool | 128 MB（`innodb_buffer_pool_size`） | 热数据必须**窄**：大字段拆表、`TEXT` 只出现在日志类字段 |
| 连接数 | `max_connections=151`，应用池 10 | 单 SQL 不能长事务、不能大范围锁 |
| 数据体量 | 单校日增商品 < 50、求购 < 50，三年总量 < 50 万行 | 不做分库分表，不做读写分离；把复杂度花在**正确性**上 |
| 时区 | 容器 `SYSTEM=CST(+08)`，`NOW()` 与北京时间一致 | 全表用 `DATETIME`（字面量），**不用 `TIMESTAMP`**；部署时固定 `--default-time-zone='+08:00'` |
| 一次写入量 | 单请求最多 1 商品 + 9 图 | 无大事务，`innodb_log_file_size` 默认即可 |

设计取向一句话：**这是一套「小数据量、强一致、无资金流转」的库**。所以索引求准不求多，约束尽量下沉到 DB，商品/求购的状态流转不允许靠应用代码自觉。

---

## 2. 命名与字段规范

| 规则 | 约定 | 理由 |
| --- | --- | --- |
| 表前缀 | `ct_`（campus trade） | 与同实例历史表区分，`SHOW TABLES` 一眼可辨 |
| 主键 | `id BIGINT UNSIGNED AUTO_INCREMENT`（配置类用 `INT`） | 单机自增足够；纯信息撮合后不再有业务单号 |
| 金额 | `DECIMAL(10,2)`，**禁用 FLOAT/DOUBLE** | 标价/预算要精确到分，浮点累加会出错 |
| 时间 | `DATETIME` + `DEFAULT CURRENT_TIMESTAMP` | `TIMESTAMP` 会随会话时区换算，跨时区读出来会差 8 小时 |
| 枚举 | `TINYINT` + 列注释写全枚举 | 不用 `ENUM` 类型：加值要 DDL，且排序按定义序号易错 |
| 布尔 | `TINYINT(0/1)`，命名 `is_xxx` / `xxx_enabled` | MySQL 无原生 BOOLEAN |
| 逻辑删除 | 用**状态位**（商品 `status=5`、用户 `status=2`），不加 `deleted` 列 | 业务查询永远带状态条件，多一个 `deleted` 只会多一个漏加的地方 |
| 图片/附件 | 只存 URL 与顺序，二进制进磁盘 | 图片进库会让 buffer_pool 瞬间失效 |
| 冗余 | 仅 1 处：`ct_product.cover_url`（= `sort` 最小图片的 URL） | 信息流/分享只需封面，避免每行回查 `ct_product_image` |

> v1.2 起不再有 `order_no` / `out_trade_no` / `refund_no` / `out_bill_no` 等业务幂等键，也不再有费率类字段。

---

## 3. 概念模型（ER）

```mermaid
erDiagram
    ct_school ||--o{ ct_product : "归属(不可变)"
    ct_school ||--o{ ct_wanted : "归属(不可变)"
    ct_school ||--o{ ct_user : "当前学校"

    ct_user ||--o{ ct_product : "发布"
    ct_user ||--o{ ct_wanted : "求购"
    ct_user ||--o{ ct_favorite : "收藏"
    ct_user ||--o{ ct_message : "接收"
    ct_user ||--o{ ct_subscription : "订阅"
    ct_user ||--o{ ct_wx_quota : "订阅额度"

    ct_category ||--o{ ct_product : "分类"
    ct_category ||--o{ ct_wanted : "分类"

    ct_product ||--o{ ct_product_image : "1-9 图"
    ct_product ||--o{ ct_favorite : "被收藏"
    ct_product ||--o{ ct_product_share : "分享加权"

    ct_role ||--o{ ct_admin : "角色"
    ct_admin ||--o{ ct_admin_log : "操作留痕"

    ct_product {
        bigint id PK
        int school_id "归属"
        decimal price "标价"
        tinyint status "0/1/3/4/5"
        datetime rank_time "排序时间"
    }
    ct_wanted {
        bigint id PK
        int school_id "归属"
        decimal budget_max "预算上限"
        tinyint status "0-4"
    }
```

> 说明：ER 中省略了 `ct_contact_view`、`ct_alert_log`、`ct_ai_log`、`ct_config`、`ct_admin_log` 的连线，它们不与业务实体强关联（留痕/日志/配置类）。
> v1.2 起 `ct_order` 及其 6 张从属表（订单状态留痕、交付凭证、支付、退款、结算、钱包）已删除。

---

## 4. 表清单（18 张）

| 域 | 表 | 说明 | 预估行数（1 年 / 1365 校） |
| --- | --- | --- | --- |
| 基础 | `ct_school` | 学校，隔离根 | 1365（教育部 2025 本科名单全量） |
| 基础 | `ct_category` | 一级分类 | 8（2026-11-17 调整为校园服务导向：服务/跑腿/数码/图书/生活/美妆/宿舍好物/其他；教材/考研/服饰/运动/乐器停用，存量商品迁移至图书/其他） |
| 基础 | `ct_user` | 用户 | 3 万 |
| 商品 | `ct_product` | 商品（在售/已下架/已售出/违规/删除） | 8 万 |
| 商品 | `ct_product_image` | 商品图 | 40 万 |
| 触达 | `ct_contact_view` | 联系方式查看留痕（仅求购） | 20 万 |
| 触达 | `ct_message` | 站内消息 | 60 万（增长最快） |
| 触达 | `ct_favorite` | 收藏（= 降价订阅） | 5 万 |
| 触达 | `ct_wanted` | 求购 | 2 万 |
| 触达 | `ct_subscription` | 提醒订阅 | 6 万 |
| 触达 | `ct_alert_log` | 提醒发送记录 | 40 万 |
| 触达 | `ct_wx_quota` | 微信订阅额度 | 12 万 |
| 触达 | `ct_product_share` | 分享记录 | 10 万 |
| 触达 | `ct_ai_log` | AI 调用日志 | 10 万 |
| 后台 | `ct_role` | 角色 | 4 |
| 后台 | `ct_admin` | 管理员 | < 20 |
| 后台 | `ct_config` | 参数（键唯一） | 31 |
| 后台 | `ct_admin_log` | 后台操作日志 | 1 万 |

容量估算：最大表 `ct_message` 60 万行 × ~0.35 KB ≈ 210 MB，含索引约 400 MB；全库三年 < 1.2 GB。**磁盘不是约束，索引质量才是。**

---

## 5. 核心表字段字典（业务最易错的部分）

### 5.1 `ct_wanted`（求购）

求购**只撮合、不产生交易记录**（BR-11），所以表里没有任何结算字段，只有 `budget_min` / `budget_max`。
`budget_max` 必填，`CHECK (budget_max > 0 AND (budget_min IS NULL OR budget_max >= budget_min))` 挡住倒挂。
`status`：0 有效 / 1 已解决 / 2 已过期 / 3 已关闭 / 4 违规下架；过期由 `expire_time`（发布 +15 天）惰性判定。

### 5.2 `ct_product`（商品）

`rank_time` 是**排序时间**，不是发布时间：默认 = `create_time`；分享加权时被改写（见 §8.2）。
`status`：0 在售 / 1 已下架 / 3 已售出 / 4 违规下架 / 5 已删除 —— 逻辑删除即 `status=5`，`2（交易中）`自 v1.2 起废弃。
`sold_time` 只在卖家手动「标记已售出」时写入，供 AI 价格参考按 `idx_school_sold` 取近 90 天成交样本；重新上架不清空该列（保留最近一次售出时间，便于统计）。
`cond_level` 而非 `condition`：`CONDITION` 是 MySQL 保留字（`DECLARE ... CONDITION`），直接用会到处要求反引号。

### 5.3 `ct_user`（v1.1 新增三列，与用户偏好/合规有关）

| 字段 | 类型 | 默认 | 规则 |
| --- | --- | --- | --- |
| `alert_enabled` | `TINYINT` | `1` | 提醒总开关。只对**订阅类**模板生效（`NEW_PRODUCT`/`PRICE_DROP`/`WANTED_HIT`）；系统通知不受该开关约束 |
| `agreement_version` | `VARCHAR(16)` | `''` | 已同意的协议版本，**空串 = 从未同意**。判定「是否需重认」用**与 `mk.site.agreement.version` 比较**，不存布尔 |
| `agreement_time` | `DATETIME` | `NULL` | 最近一次同意时间，合规举证用 |

三条设计理由（都是"用 Redis 会踩"的地方）：

1. **不存 `is_agreed BOOLEAN`**：协议升版时必须批量刷布尔值，漏刷的用户会被判定为"已同意新协议"，等于伪造同意记录。存版本号则天然正确——新版本号一改，所有人的旧值都不再匹配。
2. **同意时间必须落库**：争议或监管问询时，"谁在何时同意了哪一版"是要拿出来的证据，缓存里的 TTL 数据不算。
3. **`alert_enabled` 落库**：Redis 清库/换实例会让用户"关掉的提醒自己又开了"，这是当场可感知的体验事故，成本只是一列。

> 三列都不建索引：查询永远按主键 `id` 命中（token 里带 `uid`），不存在"按用户状态筛用户"的场景；真要群发统计再走全表扫（3 万行，可接受）。

### 5.3b `ct_user`（v1.7 新增两列：发布联系方式自动带）

| 字段 | 类型 | 默认 | 规则 |
| --- | --- | --- | --- |
| `wechat` | `VARCHAR(64)` | `''` | 资料中心微信号。发布/编辑商品时 `contact.wechat` 缺项自动取此值，且发布时填的新值**同步写回**（商品联系方式顺带沉淀到用户维度） |
| `qq` | `VARCHAR(32)` | `''` | 资料中心 QQ 号，语义同上 |

- 手机号**不新增列**：复用既有 `phone_cipher / phone_hash / phone_tail`（登录已绑定），发布商品时后端解密密文自动填 `ct_product.contact_phone_cipher`，用户无需重复填。
- 隐私边界：`wechat/qq` 是"发布商品时公开给买家"的联系方式快照来源，与账号手机号（密文）分离；`GET /user/me` 只对本人返回明文。
- 与 `ct_product` 的联系方式**非强同步**：商品落库是快照（改资料不回写历史商品），只是发布/编辑时自动带默认值。

---

## 6. 索引设计与评审（附实测执行计划）

### 6.1 索引清单（18 张业务表共 62 个索引对象＝18 个主键 + 44 个二级索引，下表只列关键项）

> **口径提醒**：统计必须用 `COUNT(DISTINCT CONCAT(table_name, index_name))`；只按 `index_name` 去重会把 `idx_user_time` 这类同名索引跨表合并，数字偏小。

| 表 | 索引 | 服务的查询 |
| --- | --- | --- |
| `ct_product` | `idx_school_status_rank (school_id,status,rank_time)` | 首页信息流 |
| | `idx_school_cat_status_rank (school_id,category_id,status,rank_time)` | 分类页 |
| | `idx_seller_status (seller_id,status,create_time)` | 我的发布（按状态分组） |
| | `idx_school_sold (school_id,category_id,status,sold_time)` | AI 价格参考（近 90 天已售出） |
| `ct_contact_view` | `idx_viewer_type_time (viewer_id,biz_type,create_time)` | 求购联系方式每日频控计数 |
| | `idx_biz` / `idx_viewed_time` | 留痕回溯 / 被查看统计 |
| `ct_message` | `idx_user_read_time` | 未读数（覆盖索引） |
| | `idx_user_type_time` | 消息列表按类型筛选 |
| `ct_alert_log` | `idx_user_biz_time` | 7 天去重（覆盖索引） |
| | `idx_user_date_channel` | 每日 ≤3 条频控 |
| `ct_favorite` | `uk_user_product` / `idx_product` | 收藏；降价 fanout |
| `ct_wanted` | `idx_school_status_time` / `idx_school_cat_status` / `idx_user_status` / `idx_status_expire` | 广场 / 分流 / 我的求购 / 过期扫描 |
| `ct_config` | `uk_config_key` | 参数直读（**唯一**，防重复行） |

### 6.2 实测执行计划（临时库造数：6000 商品 / 3000 求购 / 2 万消息 / 1 万收藏 / 2 万提醒）

| 查询 | 用到的索引 | 关键指标 | 结论 |
| --- | --- | --- | --- |
| 首页信息流 `school_id=1 AND status=0 ORDER BY rank_time DESC` | `idx_school_status_rank` | `type=ref`，`rows=245`，`Backward index scan`，**无 filesort**，0.107 ms | ✅ |
| 分类页 `+category_id=4` | `idx_school_cat_status_rank` | `key_len=9`（school+cat+status 全用上），倒序扫描，无 filesort | ✅ |
| 搜索 `title LIKE '%机械%'` | `idx_school_status_rank` | 只扫本校在售 245 行，`filtered=11.11%` | ⚠️ 见 §6.3 |
| 我的发布·按状态 | `idx_seller_status` | 倒序扫描，无 filesort | ✅ |
| 求购广场 | `idx_school_status_time` | `rows=127`，`Using where`（过期过滤），无 filesort | ✅ |
| 消息未读数 | `idx_user_read_time` | `Using index`（不回表） | ✅ |
| 降价 fanout `favorite WHERE product_id=?` | `idx_product` | `rows=2` | ✅ |
| 提醒去重（7 天内） | `idx_user_biz_time` | `key_len=22` 四列全用，覆盖索引 | ✅ |
| 深分页 `LIMIT 10 OFFSET 4000` | `idx_school_status_rank` 全扫 | 2.4 ms + `Sort` | ⚠️ 见 §6.4 |

> 造数脚本与验证过程已固化，可重跑：`sql/verify_index.sh`（本文件 §12.3）。

### 6.3 为什么搜索不做全文索引（明确的取舍）

`LIKE '%kw%'` 无法用 B+Tree。三条路都评估过：

| 方案 | 结论 |
| --- | --- |
| 加 `FULLTEXT ... WITH PARSER ngram` | ❌ 不采用。ngram 默认 2 字切词，对「iPad」「F901」这类型号召回差；且写入多一套倒排维护，与「6000 行小表」的收益完全不成比例 |
| 上 ES | ❌ 单机 3.5 G 内存放不下第二个 JVM，且运维成本远超收益 |
| 保持 `LIKE` + **强制带上 `school_id + status` 前缀** | ✅ 采用。实测本校在售只有 245 行，扫完 0.1 ms 级；学校隔离天然把扫描量压到千行以内 |

**验收口径**：单校在售 > 5000 件时重评（届时先看 `slow_query_log` 里该 SQL 的 `Rows_examined`）。

### 6.4 深分页：前端必须用游标，不用 OFFSET

实测 `LIMIT 10 OFFSET 4000` 需要扫 4010 行再排序（2.4 ms，随页数线性变差）。列表接口统一改为游标：

```sql
-- 首页第二页起：带上上一页最后一条的 (rank_time, id)
SELECT id, title, price, cover_url
FROM ct_product
WHERE school_id = ? AND status = 0
  AND (rank_time, id) < (?, ?)
ORDER BY rank_time DESC, id DESC
LIMIT 20;
```

小程序是无限上滑，本来就不需要跳页，游标写法零成本。

---

## 7. 下沉到数据库的硬约束（已实测）

把最容易出错的事交给 MySQL，而不是靠代码自觉：

| 约束 | 实现 | 实测结果 |
| --- | --- | --- |
| 售价 > 0 / 购入价不扭曲 | `CHECK chk_product_price` / `chk_product_orig` | 插入 `price=0` → `ERROR 3819 Check constraint is violated` ✅ |
| 预算不倒挂 | `CHECK chk_wanted_budget` | `budget_max < budget_min` → `ERROR 3819` ✅ |
| 手机号不重复注册 | `UNIQUE(phone_hash)` | 重复 → `ERROR 1062` ✅ |
| 同一用户同商品只收藏一次 | `UNIQUE(user_id, product_id)` | 重复收藏 → `ERROR 1062`，服务端翻译为幂等成功 ✅ |

**这一层直接改变了应用代码的写法**：收藏不必再「先 SELECT 查有没有，再 INSERT」（有竞态），直接 INSERT，捕获 `1062` 即视为已收藏。

> v1.1 的「金额恒等 `total = fee + settle`」「一商品一有效订单」「一订单同时一笔处理中退款」三条约束随 `ct_order` / `ct_settlement` / `ct_refund` 一并删除（V9）。
> **商品状态流转没有 DB 级约束**：`status` 的合法跃迁由 `ProductService` 用条件更新（CAS）保证，影响行数为 0 时返回 `2009`，见 §9。

---

## 8. 与 PRD 的三处偏差（有理由，需你知晓）

### 8.1 `ct_order_proof` 已随交易域下线（v1.2 删除）

v1.1 曾为「交付凭证」新增独立表 `ct_order_proof(order_id, url, sort)`，避免把凭证挂进商品图。V9 后订单域整体消失，该表与其他 6 张交易表一起 `DROP`，**交付凭证不再有任何落库需求**（线下当面成交，凭证由双方自行留存）。

### 8.2 新增 `ct_product.rank_time`：分享加权用一个可索引的列实现

PRD 说「24h 内排序分 +N」。若写成 `ORDER BY (boost_until > NOW()) DESC, create_time DESC`，这个表达式**没法走索引**，必然 filesort。

改为维护一个 `rank_time`：

```text
初始：rank_time = create_time
分享：rank_time = LEAST(create_time + 48h, GREATEST(rank_time, NOW() + 24h))
```

效果等价于「往前挪 24 小时」，且 `ORDER BY rank_time DESC` 直接吃 `idx_school_status_rank`。上限 48h 防止长期霸榜（BR-14 说「不承诺具体位置」，语义完全兼容）。

### 8.3 新增 `ct_wx_quota`：一次性订阅额度必须落库

微信订阅消息是「授权一次 = 可推一条」，额度按模板计。没有这张表就无法实现「剩余 2 次」的 UI 提示，也无法在额度为 0 时**主动跳过**而不是调用失败。

`(user_id, template_key)` 唯一，`remain_cnt` 每次授权 +1、每次推送 -1。

---

## 9. 事务、并发与幂等口径（写代码时照此执行）

| 场景 | 写法 | 理由 |
| --- | --- | --- |
| 商品标记售出 | `UPDATE ct_product SET status=3, sold_time=NOW() WHERE id=? AND status IN (0,1)` → 影响行数 0 则失败 | 用状态 CAS，不用 `SELECT ... FOR UPDATE` 后再判断；失败返回 `2009` |
| 商品上下架 / 违规下架 | `UPDATE ct_product SET status=? WHERE id=? AND status=?` | 影响行数 0 = 并发冲突，返回「状态已变化」而不是静默成功 |
| 商品删除 | `UPDATE ct_product SET status=5 WHERE id=? AND status IN (1,3,4)` | 在售商品必须先下架，防止买家中途点进已删除详情 |
| 收藏幂等 | `INSERT INTO ct_favorite(...)` + 捕 `1062` | `uk_user_product` 兜住双击/重试，不用先查后插 |
| 求购状态流转 | `UPDATE ct_wanted SET status=? WHERE id=? AND status=?` | 已解决/已关闭不可回退 |
| 联系方式频控 | 同一事务内先 `INSERT ct_contact_view` 再汇总计数 | 留痕与计数同源，避免「计了数没留痕」导致争议时无证据 |
| 提醒分发 | 单条 `UPDATE ... WHERE id IN (SELECT ... LIMIT 100)` 或逐条 CAS | 必须限量，否则一次扫全表会长时间持锁 |
| 锁顺序 | 只锁单表，**不跨表加锁** | 交易域下线后已无「商品 → 订单 → 结算」链式更新 |

> **绝对禁止**：把 `rank_time`、`view_count` 之类易变列塞进状态 CAS 的 `WHERE`。状态判据只允许是 `id + status`，否则并发下会误判为「状态已变化」。

---

## 10. 时区、字符集与连接参数

```yaml
# docker-compose（部署时生效，需重启 mysql 容器）
command:
  - --default-time-zone=+08:00
  - --character-set-server=utf8mb4
  - --collation-server=utf8mb4_0900_ai_ci
  - --innodb-buffer-pool-size=128M
  - --max-connections=151
  - --slow-query-log=1
  - --long-query-time=1
```

JVM 侧：`-Duser.timezone=Asia/Shanghai`；JDBC URL 加 `serverTimezone=Asia/Shanghai&characterEncoding=utf8mb4`。
**两侧必须一致**，否则求购过期判定、分享加权的时间窗会整体偏 8 小时 —— 这类 bug 在测试环境（都跑本机）永远复现不出来。

> 当前容器是 `SYSTEM=CST`，恰好正确；但 `SYSTEM` 依赖宿主环境，镜像升级或换机就会漂。`--default-time-zone` 是显式钉死，不加这一条等于埋雷。

---

## 11. 备份、归档与容量

| 项 | 方案 |
| --- | --- |
| 每日备份 | `mysqldump --single-transaction --routines campus_market > dump.sql` 后 `gzip`，保留 14 天，落 `/opt/campus-market/backup/` |
| 备份校验 | 每日 `gzip -t` + 每周一次「恢复到临时库并 `CHECK TABLE`」 |
| 异地 | 每周拉回本地一份（当前已开始执行） |
| 归档 | `ct_message` / `ct_alert_log` / `ct_ai_log` / `ct_contact_view` 超 180 天按月归档到 `*_history` 表后删除主表数据 |
| 监控 | `slow_query_log`（>1s）+ 表行数周报；`Rows_examined / Rows_sent > 100` 视为待优化 |

> **V9 前置动作**：`DROP TABLE` 不可回滚，执行前必须完成一次全库 `mysqldump` 并校验可恢复。

---

## 12. 可重复执行的验证

### 12.1 建表与初始化

```bash
ssh root@101.37.78.97
cd /opt/campus-market/sql
docker exec -i -e MYSQL_PWD='<MK_DB_PASSWORD>' mk-mysql mysql --default-character-set=utf8mb4 -umk campus_market < schema.sql
docker exec -i -e MYSQL_PWD='<MK_DB_PASSWORD>' mk-mysql mysql --default-character-set=utf8mb4 -umk campus_market < data.sql
```

### 12.2 结构与数据自检（V9 执行后）

```sql
SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='campus_market';      -- 18
-- 注意：statistics 每个「索引列」一行 → COUNT(*) 得的是列数不是索引数
-- 也不能用 COUNT(DISTINCT index_name)：同名索引在不同表会被合并（数字偏小，错的）
SELECT COUNT(DISTINCT CONCAT(table_name, index_name)) FROM information_schema.statistics WHERE table_schema='campus_market';  -- 64（62 业务 + mk_schema_history 2）
SELECT COUNT(*) FROM information_schema.check_constraints WHERE constraint_schema='campus_market'; -- 3
SELECT COUNT(*) FROM ct_school;   -- 1365
SELECT COUNT(*) FROM ct_config;   -- 31
SELECT COUNT(*) FROM ct_role;     -- 4
SELECT COUNT(*) FROM ct_product WHERE status = 2;  -- 0（V9 已回填为 1）
```

### 12.3 索引验证（可重跑）

`sql/verify_index.sh`：建临时库 `mk_perf` → 造 6000/3000/20000 行 → 打印关键 SQL 的 `EXPLAIN` 与 `EXPLAIN ANALYZE` → **自动 drop 临时库**。
要求：任何一条出现 `type=ALL`（除搜索外）或「大结果集 + Using filesort」，视为索引失效。

### 12.4 约束验证（可重跑）

`sql/verify_constraint.sql`：3 条「应当报错」的插入（`price=0`、`budget_max < budget_min`、重复 `phone_hash`）+ 1 条「应当成功」的重复收藏幂等验证，全部以 `--force` 执行并打印错误码。

---

## 13. 决策记录

| # | 事项 | 结论 | 影响 |
| --- | --- | --- | --- |
| Q1 | 手机号存储方式 | **已按 B 实现**：AES-256-GCM 密文 + SHA-256(phone+pepper) 索引 | 需要 `MK_PHONE_PEPPER` 与加解密工具类 |
| Q2 | 学籍核验 | **不做**，`ct_user` 无学籍字段 | 「本校」是自选而非已核验，文案不得宣称「已认证」 |
| Q3 | 求购是否开放直接联系 | **开放**（`contact_*` 已建），每日查看上限 10 次 | 接口层限流，键 `mk.wanted.contact.daily.limit` |
| Q4 | 买家侧是否隐藏服务费 | **作废（v1.2）**：服务费随交易域下线，`mk.fee.*` 配置键与 `settle_amount` 一并删除 | 无 |
| Q5 | 是否接虚拟号（隐私号） | **不接** | 若要接，`contact_phone_*` 旁加 `virtual_no` 即可，不需改主结构 |
| Q6 | 图片上限定 5 MB | **已按 5 MB 写入** `ct_config` | 与原项目 10 MB 不同 |
| Q7 | 提醒开关 / 协议同意的存储位置 | **落库 `ct_user`**（`alert_enabled` / `agreement_version` / `agreement_time`），不用 Redis | 见 §5.3；迁移脚本已备 |
| Q8 | 是否保留订单/支付/退款/结算 | **不保留（v1.2）**：平台只撮合、不经手资金 | 7 张表由 V9 删除；历史数据按产品决策彻底删除，删前必备份 |

---

## 14. 上线 DDL 铁律（成本最高的一条经验）

1. **`sql/` 里有文件 ≠ 生产已执行**。每次发版必须跑一遍「表结构体检」：
   ```sql
   -- mapper 里引用的表 vs 生产实际表，差集必须为空
   SELECT table_name FROM information_schema.tables WHERE table_schema='campus_market';
   ```
2. **DDL 与代码同批发布**，不允许「先发代码，回头补表」。
3. 所有变更脚本进 `sql/migrate/` 并**幂等**（`IF NOT EXISTS` / `ADD COLUMN IF NOT EXISTS` 不支持时用存储过程判 `information_schema`，见 `20261025_v1.1_*.sql`）。
4. 变更前必备份；`ALTER` 大表用 `ALGORITHM=INPLACE, LOCK=NONE` 并先在临时库试跑。
5. **`config_key` 类字典表必须有唯一索引** —— 原项目就因为没有唯一键，参数页重复「新增」产生了重复行，直读 `limit 1` 取到旧值，导致费率长期不生效。
6. **删表类迁移（如 V9）先备份、再验证、后执行**，并在脚本内保留幂等守卫（`DROP TABLE IF EXISTS`），确保重复执行影响 0 行。

---

**文档结束 · v1.2 · 交付态 18 表 / 62 索引对象 / 3 约束 / 31 条参数（生产已于 2026-10-28 执行 Flyway V9 生效）**

增量脚本：`sql/migrate/20261025_v1.1_fee_visible_user_flags.sql`（v1.1，幂等）、`V9__remove_trade_domain.sql`（v1.2，幂等）。新建库跑 `schema.sql` + `data.sql` 即含全部变更，**无需**再跑 migrate。
