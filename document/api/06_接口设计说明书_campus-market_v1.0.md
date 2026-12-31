# campus-market 校园集市 · 接口设计说明书 v1.1

| 项 | 内容 |
| --- | --- |
| 项目 | campus-market 校园集市（微信小程序 + 管理后台） |
| 阶段 | 阶段 5 · 页面与接口设计 |
| 版本 | v1.2（2026-10-28，纯信息撮合改造：交易域整体下线；v1.1 见 §7 决策） |
| 上游依据 | `00_产品方案说明书`、`01_需求规格说明书`（80 条 FR）、`03_系统架构设计说明书`、`05_数据库设计说明书` + `sql/schema.sql`(18 表) |
| 下游交付 | 阶段 6 编码（`mk-backend` Controller/DTO）、管理端 `api/`、小程序 `api/` 请求层 |
| 配套文件 | `openapi.yaml`（OpenAPI 3.0.3，可生成 Mock 与类型）、`verify_api.py`（契约自检） |

**v1.2 相对 v1.1 的变化**（2026-10-28，纯信息撮合改造）：

1. **交易域整体下线**：订单、支付、退款、结算、收款授权五组接口与对应 7 个页面全部移除，平台不经手资金。
2. 商品详情页「立即购买」改为 **「联系卖家」**，直接复用 `GET /products/{id}/contact`（联系方式即成交入口）。
3. 新增 **`POST /products/{id}/sold`**：卖家手动标记已售出，可随时 `POST /products/{id}/on-shelf` 重新上架。
4. 商品状态机去掉 `TRADING(2)`，改为 0 在售 / 1 已下架 / 3 已售出 / 4 违规 / 5 删除（Flyway V9 将历史 `2` 回填为 `1`）。
5. 3xxx 交易域错误码与 `mk.fee.*` / `mk.order.*` / `mk.refund.*` / `mk.settle.*` 配置键整体退役，码值不重编号。

**v1.1 相对 v1.0 的变化**（决策见 §7）：

1. 买家侧服务费展示由"写死隐藏"改为后台配置（**v1.2 已随交易域下线移除**）。
2. `ct_user` 新增 `alert_enabled` / `agreement_version` / `agreement_time` 三列，提醒开关与协议同意**从 Redis 迁到数据库**。
3. 新增 5 个配置键（`data.sql` 37 → 42 条），补齐协议版本与协议地址的出处。
4. `PUT /subscriptions/settings` 删除 `wxEnabled`（无 UI 支撑）；`GET` 同路径返回免打扰时段与日上限。
5. 商品联系方式限额由代码常量改为 `mk.product.contact.daily.limit`。

**阅读方式**：§1 是全局约定（先读，约 5 分钟）；§3 是"点哪个按钮调哪个接口"的映射表（前端看这节）；§4 是逐接口契约（后端看这节）；§5 是 6 条关键链路时序（联调时看）。

---

## 0. 设计目标与不做什么

**目标**：让 17 页 UI 的每一个交互都能落到唯一确定的接口上，且**接口不能反过来推翻已定的数据模型**。

三条硬约束（来自上游，任何接口设计不得违反）：

1. **数据边界只来自 token**：`schoolId` 一律从 JWT 取，**任何接口都不接受前端传 `schoolId` 作为数据范围**（架构 §9.1 / QA-6）。跨校浏览的唯一合法路径是"切校 → 换 token"。
2. **平台不经手资金**：不设订单/支付/退款/结算接口，成交金额与交付方式由买卖双方线下自行商定；平台只提供联系方式与信息撮合。
3. **商品状态机是唯一真相**：接口只表达"动作"（`on-shelf` / `off-shelf` / `sold` / `delete`），状态变更一律 `WHERE status=?` 的 CAS，不提供任意改状态的入口。

**不做**：不做 GraphQL、不做 BFF 聚合层、不做多版本共存（v1 命名只在路径不带版本号，未来真需要时再加 `/v2`）。理由：单校在售量千级、客户端只有一个，聚合与版本化都是纯成本。

---

## 1. 通用约定

### 1.1 基础路径与环境

| 项 | 值 |
| --- | --- |
| 小程序 API | `https://hyfastservice.com/mk/api` → 宿主 nginx `proxy_pass http://127.0.0.1:8082/api/` |
| 管理后台 API | 同域同前缀，路径以 `/admin` 开头 |
| 图片 | `https://hyfastservice.com/mk/upload/{yyyy}/{MM}/{dd}/{uuid}.jpg`（返回**相对路径**，见 1.9） |
| 协议 | 仅 HTTPS，强制；HTTP 由 nginx 301 |

> 路径前缀 `/mk` 由 nginx 剥离后转发，**Spring Controller 里写的路径不含 `/mk`**，即 `@RequestMapping("/products")` 对外是 `/mk/api/products`。openapi.yaml 的 `servers.url` 已含 `/mk/api`，代码生成时注意去掉。

### 1.2 统一响应体

```json
{ "code": 0, "msg": "ok", "data": { }, "traceId": "3f9a1c2e8b7d4a10" }
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `code` | int | `0` 成功，其余为业务错误码（见 §1.4）。**判断成败只看 code，不看 HTTP status** |
| `msg` | string | 面向用户的文案，可直接 toast；技术细节不进 msg（进日志） |
| `data` | object/array/null | 业务数据，出错时为 `null` |
| `traceId` | string | 全链路 id，报障时用户可截屏，服务端用它 grep 日志 |

**HTTP status 只表达传输层语义**，与 `code` 解耦：

| status | 何时用 |
| --- | --- |
| 200 | 一切业务响应（含业务失败） |
| 401 | token 缺失/过期/验签失败（前端统一跳登录，不再重试） |
| 403 | token 有效但身份不符（如普通用户访问 `/admin/**`） |
| 413 | 上传超限（nginx 层先拦） |
| 429 | 网关/应用限流 |
| 500 | 未捕获异常（`code=1006`） |
| 502/504 | 网关层后端不可用 |

前端请求层统一伪代码：

```
若 status==401 → 清 token → 重新 wx.login（不弹 toast）
若 status==200 且 code==0 → 返回 data
若 status==200 且 code!=0 → throw BizError(code,msg)，由调用方决定 toast 还是就地展示
```

### 1.3 鉴权与身份

```
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
```

| 项 | 约定 |
| --- | --- |
| 算法 | HS256，密钥 `MK_JWT_SECRET`（环境变量，不入库） |
| Payload | `{ "uid": 10023, "schoolId": 3, "scope": "user", "exp": 1793... }`；**不放 openid、不放手机号** |
| 有效期 | 7 天；**不做 refresh token**，过期即重新 `wx.login`（静默，用户无感） |
| 重新签发时机 | ① 首次登录 ② 切校（`schoolId` 变） ③ 绑定手机号后（补 `hasPhone` 声明） |
| 管理端 | 同一套 header，`scope="admin"` + `roleCode` + `dataScope`（`ALL` / `SCHOOL`）+ `adminSchoolId` |
| 白名单（免鉴权） | `POST /auth/login`、`GET /schools*`、`GET /categories`、三个微信回调、`GET /configs/public` |

**v1.2 游客浏览模型（2026-10-26 修订）**：

1. **启动不再静默登录**。游客 = 无 token 状态，可自由浏览学校列表、商品列表/搜索/详情、求购广场/详情、分类。
2. **游客的学校存在本地**（`wx.setStorageSync('mk_school')`），不经服务端。游客调浏览接口时把本地学校作为 `guestSchoolId` **query 参数**传给 P02/P03/W01/W09 四个接口；**带合法 token 时该参数被忽略，一律以 token 内的 schoolId 为准**（学校隔离不可被参数绕过；参数只对「无 token」请求生效）。
3. **写操作一律登录门**：购买/收藏/发布/发求购/看消息/看订单等，前端 `requireLogin` 跳登录页（微信一键登录），登录成功回原页自动继续原操作（`__afterLogin` 机制）。
4. 登录后首次选校走正常 `PUT /user/school`（重签 token）；游客期间选的学校在登录后沿用（登录成功前端检测本地学校与 token 不一致时调 A05 换校）。

**身份判定一律在服务端**。"是不是卖家""能不能看联系方式""这个订单归不归我"全部由后端用 `uid` 比对行数据，**不接受前端传 `role` 决定权限**（`role=BUY|SELL` 只作为列表查询的**筛选意图**，服务端仍以 `buyer_id/seller_id` 为最终条件）。

### 1.4 错误码表

五段式：`1xxx` 通用 / `2xxx` 内容域 / `3xxx` 交易域 / `4xxx`~`6xxx` 触达与 AI / `9xxx` 后台。**同一 code 的含义全局唯一，不复用、不改义**。

| code | 常量 | 用户文案（msg） | 触发场景 |
| --- | --- | --- | --- |
| 0 | `SUCCESS` | ok | — |
| 1001 | `PARAM_INVALID` | 参数有误，请检查后重试 | Bean Validation 失败，`data.errors` 带字段级明细 |
| 1002 | `UNAUTHORIZED` | 登录已失效，请重新进入 | token 缺失/过期（HTTP 401） |
| 1003 | `FORBIDDEN` | 无权进行该操作 | 非本人资源、越权访问（HTTP 403） |
| 1004 | `NOT_FOUND` | 内容不存在或已删除 | 通用兜底 |
| 1005 | `RATE_LIMITED` | 操作太快了，请稍后再试 | 应用级限流（HTTP 429） |
| 1006 | `SERVER_ERROR` | 系统繁忙，请稍后再试 | 未捕获异常（HTTP 500） |
| 1007 | `SCHOOL_NOT_SELECTED` | 请先选择学校 | `schoolId` 为空，前端跳 p01 |
| 1008 | `SCHOOL_MISMATCH` | 该商品属于其他学校 | 跨校下单，前端弹切校 |
| 1009 | `CONTENT_REJECTED` | 内容包含违规词：{words} | 机审命中，`data.words` 返回命中词 |
| 1010 | `IDEMPOTENT_REPLAY` | 已处理，请勿重复提交 | **不返回给用户**，仅日志内部标记 |
| 1101 | `LOGIN_CODE_INVALID` | 登录失败，请重新进入小程序 | `code2session` 失败/失效 |
| 1102 | `USER_BANNED` | 账号已被限制使用 | `ct_user.status=1` |
| 1103 | `PHONE_ALREADY_BOUND` | 该手机号已绑定其他账号 | `uk_phone_hash` 冲突（1062） |
| 1104 | `PHONE_DECRYPT_FAILED` | 手机号获取失败，请重试 | `getPhoneNumber` 解密失败 |
| 1105 | `ACCOUNT_HAS_ACTIVE_ORDER` | 有进行中的订单，暂不能注销 | 注销前置校验 |
| 1106 | `ACCOUNT_HAS_PENDING_SETTLE` | 有未到账的收入，暂不能注销 | 注销前置校验 |
| 1107 | `AGREEMENT_NOT_ACCEPTED` | 请先阅读并同意用户协议 | 首次登录未勾选（FR-603） |
| 1108 | `PHONE_REQUIRED` | 请先完成手机号授权 | v1.3 真用户门槛：发布/下单时未绑手机号（`phone_hash` 为空） |
| 1201 | `SCHOOL_DISABLED` | 该学校暂未开放 | `ct_school.status=1` |
| 2001 | `PRODUCT_NOT_FOUND` | 商品不存在或已下架 | 含逻辑删除 |
| 2002 | `PRODUCT_NOT_ON_SALE` | 商品已下架或已售出 | 非 `status=0` |
| 2003 | `PRODUCT_OWN` | 不能购买自己发布的商品 | `seller_id=uid` |
| 2004 | `PRODUCT_PRICE_CHANGED` | 价格已更新，请确认后重新提交 | 下单时 `price` 与快照不一致 |
| 2005 | `PRODUCT_PRICE_TOO_LOW` | 售价不能低于 ¥{min} | 低于动态下限（`data.minPrice`） |
| 2006 | `PRODUCT_EDIT_FORBIDDEN` | 当前状态不支持编辑 | 交易中/已售出/违规下架 |
| 2007 | `PRODUCT_DELETE_FORBIDDEN` | 有进行中的订单，不能删除 | `status in (2,3)` |
| 2008 | `PRODUCT_IMAGE_INVALID` | 请上传 1-9 张图片 | 数量/尺寸越界 |
| 2009 | `PRODUCT_STATUS_ILLEGAL` | 商品状态已变化，请刷新 | 商品 CAS 影响 0 行（上下架/标记售出） |
| 2011 | `CATEGORY_NOT_FOUND` | 分类不存在或已停用 | — |
| 2101 | `FILE_TOO_LARGE` | 图片不能超过 5MB | — |
| 2102 | `FILE_TYPE_UNSUPPORTED` | 仅支持 jpg/png/webp | — |
| 2103 | `UPLOAD_FAILED` | 图片上传失败，请重试 | 落盘/压缩异常 |
| 3001 | `ORDER_NOT_FOUND` | 订单不存在 | **已下线**（纯信息撮合，码值保留不重编号，下不赘述） |
| 3002 | `ORDER_STATUS_ILLEGAL` | 订单状态已变化，请刷新 | 状态机不允许该动作（CAS 失败） |
| 3003 | `ORDER_PAY_EXPIRED` | 订单已超时关闭 | `trade_status=4` |
| 3004 | `ORDER_CONFLICT` | 该商品已被他人抢先下单 | `uk_product_active` 冲突（1062） |
| 3005 | `ORDER_LOCK_BUSY` | 下单人数较多，请稍后重试 | 行锁等待超时 |
| 3006 | `ORDER_NOT_PARTICIPANT` | 你不是该订单的参与方 | `uid` 既非买家也非卖家 |
| 3007 | `ORDER_PROOF_INVALID` | 请上传 1-3 张交付凭证 | — |
| 3008 | `ORDER_CONTACT_LOCKED` | 支付后才能查看对方联系方式 | 未 `pay_status=1` |
| 3101 | `PREPAY_FAILED` | 唤起支付失败，请重试 | 微信下单接口失败 |
| 3102 | `PAY_AMOUNT_MISMATCH` | 支付金额校验失败 | 回调金额 ≠ 订单金额（**告警**） |
| 3103 | `PAY_NOTIFY_INVALID` | — | 回调验签/解密失败（不回给用户） |
| 3104 | `PAY_CLOSED` | 订单已关闭 | 关单后仍发起支付 |
| 3201 | `REFUND_ALREADY_EXISTS` | 已有一笔退款处理中 | `uk_order_active` 冲突 |
| 3202 | `REFUND_STATUS_ILLEGAL` | 退款单状态已变化，请刷新 | 重复同意/驳回 |
| 3203 | `REFUND_NOT_ALLOWED` | 当前订单状态不支持退款 | 仅待交付/待确认 |
| 3204 | `REFUND_WX_FAILED` | 退款发起失败，已转人工处理 | 微信退款接口失败 |
| 3205 | `REFUND_SELLER_ONLY` | 仅卖家可处理该退款 | — |
| 3301 | `SETTLE_AMOUNT_TOO_LOW` | 结算金额过低，暂无法转账 | 应结 < ¥0.10 |
| 3302 | `SETTLE_NOT_ARRIVED` | 尚未到账，请稍后刷新 | 确认收款后查询未到账 |
| 3401 | `TRANSFER_AUTH_FAILED` | 收款授权发起失败，请重试 | 微信授权接口失败/未配置回调 |
| 3402 | `TRANSFER_AUTH_REQUIRED` | 请先完成收款授权 | 发布前强门槛未通过 |
| 3403 | `TRANSFER_AUTH_QUERY_FAILED` | 收款授权状态查询失败，请稍后重试 | 授权查单失败 |
| 4001 | `WANTED_NOT_FOUND` | 求购不存在 | — |
| 4002 | `WANTED_EXPIRED` | 该求购已失效 | 过期/关闭/已解决 |
| 4003 | `WANTED_CONTACT_LIMIT` | 今日查看联系方式次数已用完 | 全局每日 200 次 / 单发布者每日 100 次（v1.9） |
| 4004 | `WANTED_STATUS_ILLEGAL` | 当前状态不支持该操作 | — |
| 4005 | `WANTED_BUDGET_INVALID` | 预算区间填写有误 | `max<=0` 或 `max<min` |
| 5001 | `MESSAGE_NOT_FOUND` | 消息不存在 | — |
| 5002 | `SUBSCRIPTION_LIMIT` | 订阅数量已达上限 | 关键词/分类各 ≤10 |
| 5003 | `SUBSCRIPTION_DUPLICATE` | 已订阅该条件 | `uk_user_type_target` 冲突（幂等返 0） |
| 5004 | `WX_QUOTA_EMPTY` | 订阅额度不足 | `ct_wx_quota.remain_cnt=0`（内部，不弹窗） |
| 6001 | `AI_DISABLED` | 智能填写暂不可用 | `mk.ai.enabled=0` |
| 6002 | `AI_DAILY_LIMIT` | 今日智能填写次数已用完 | 每日 20 次（FR-1004） |
| 6003 | `AI_IMAGE_REQUIRED` | 请先上传一张商品图 | 图生文前置 |
| 9001 | `ADMIN_LOGIN_FAILED` | 账号或密码错误 | — |
| 9002 | `ADMIN_LOCKED` | 密码错误次数过多，请 15 分钟后再试 | FR-701 |
| 9003 | `ADMIN_FORBIDDEN` | 无该功能权限 | RBAC 权限码不匹配 |
| 9004 | `CONFIG_KEY_NOT_FOUND` | 参数不存在 | 改配置时键不存在（**禁止新增**，见 §6.2） |

> **错误码纪律**：新增错误码必须同时在本文档与 `ErrorCode.java` 登记，且 `msg` 是可展示的中文。禁止把 `e.getMessage()` 透出给用户（会泄露 SQL 与表名）。

### 1.5 分页

C 端列表（信息流、消息、求购、收藏、我的发布）**全部用游标分页**，不用 `page/offset`：

```
GET /products?cursor=eyJ0IjoiMjAyNi0xMC0yNSAxMDozMDowMCIsImkiOjEwMjR9&limit=20
→ { "list": [...], "nextCursor": "eyJ0IjoiLi4uIiwiaSI6MTAwMH0", "hasMore": true }
```

| 项 | 约定 |
| --- | --- |
| `cursor` | **不透明字符串**（base64 of `{t: 排序时间, i: id}`），前端只做原样回传，**禁止解析或拼接** |
| `limit` | 默认 20，上限 50；管理端列表默认 20 上限 100 |
| 结束 | `hasMore=false` 且 `nextCursor=null` |
| 排序键 | 商品流 `(rank_time, id) DESC`；求购/消息 `(create_time, id) DESC` —— 与 `05_数据库设计说明书` 的索引一一对应，**改排序必须同时改索引** |
| 管理端 | 需显示总数与跳页，用 `page/pageSize`，响应带 `total`（`COUNT(*)` 走覆盖索引） |

**为什么游标**：`OFFSET 4000` 实测 2.4ms 且随页数线性恶化，而小程序是深度滚动场景；游标同时免疫"翻页期间有新数据插入导致的重复/漏项"。

### 1.6 时间、金额、枚举

| 类型 | 约定 | 反例（禁止） |
| --- | --- | --- |
| 金额 | `string`，两位小数，如 `"45.80"` | `45.8` / `45.800000001`（double 精度） |
| 时间 | `"yyyy-MM-dd HH:mm:ss"`，服务端东八区 | 毫秒时间戳、ISO 带 Z |
| 日期 | `"yyyy-MM-dd"` | — |
| 年龄/剩余时间 | 服务端算好的**秒数**：`payExpireInSec` / `autoConfirmInSec` | 前端用本地时钟减时间（手机时间可改） |
| ID | 商品/订单用**字符串**（`id` 为 BIGINT，避免 JS 精度丢失：超过 2^53 会截断） | 数字型 BIGINT |
| 布尔 | `true/false` | `0/1`（前后端不一致易错） |
| 空 | 明确 `null`，不返回 `""` 表示"无" | — |

枚举统一以**字符串**出现在 JSON 中，由服务端做 `code→label` 转换，前端只渲染 `label`（避免前端硬编码中文）：

| 枚举 | 取值 |
| --- | --- |
| `productStatus` | `ON_SALE` / `OFF_SHELF` / `SOLD` / `VIOLATED` / `DELETED`（`TRADING` 已随交易域移除） |
| `condLevel` | `NEW` / `LIKE_NEW` / `LIGHT_USED` / `HEAVY_USED` |
| `deliveryType` | `MEET` / `PICKUP` |
| `wantedStatus` | `ACTIVE` / `RESOLVED` / `EXPIRED` / `CLOSED` / `VIOLATED` |

### 1.7 幂等

| 操作 | 幂等键 | 服务端实现 | 重复请求返回 |
| --- | --- | --- | --- |
| 创建订单 | `(product_id, active_flag)` 唯一索引 | 直接 INSERT 捕 1062，**不先 SELECT** | `3004`；若同买家同商品已有未支付单，返回**该单**（`code=0`） |
| 支付回调 | `out_trade_no` | `UPDATE ct_payment SET status=1 WHERE status=0` 影响行数 0 即重复 | 200 SUCCESS（微信要求） |
| 发起支付 | `order_id` | 复用未过期 `prepay_id`，过期则刷新 | 新 `payParams` |
| 退款申请 | `(order_id, active_flag)` | INSERT 捕 1062 | `3201` |
| 退款执行 | `out_refund_no` | 微信侧幂等 + 本地状态 CAS | 首次结果 |
| 确认收货 | `trade_status` CAS | `UPDATE ... WHERE trade_status=2` | `3002` |
| 上传凭证 | `(order_id, url)` 唯一 | 已存在则跳过 | 首次结果 |
| 结算转账 | `out_bill_no` | 重试用同一单号 | 首次结果 |

**前端义务**：提交类按钮点击后立即 `disabled`，不依赖服务端去重（服务端是第二道闸，不是第一道）。

### 1.8 频控与配额

| 对象 | 限额 | 来源 | 超限返回 |
| --- | --- | --- | --- |
| 登录 | 单 IP 60 次/小时 | 代码常量 | `1005` |
| 发布商品 | 单用户 10 条/日 | `mk.product.daily.limit` | `1005` |
| 发布求购 | 单用户 5 条有效 + 20 次/日 | `mk.wanted.max.active` / 代码常量 | `1005` |
| 图片上传 | 单用户 100 张/日 | 代码常量 | `1005` |
| AI 生成 | 单用户 20 次/日 | `mk.ai.daily.limit` | `6002` |
| 商品联系方式查看 | 全局 200 次/日 + 单卖家 100 次/日 | `mk.product.contact.daily.limit` / `mk.product.contact.per.seller.daily.limit` | `1005` |
| 求购联系方式查看 | 全局 200 次/日 + 单发布者 100 次/日 | `mk.wanted.contact.daily.limit` / `mk.wanted.contact.per.publisher.daily.limit` | `4003` |
| 订阅消息 | 单用户 3 条/日，22:00–08:00 不推 | `mk.alert.daily.limit` + `mk.alert.quiet.*` | 静默顺延（无接口错误） |

计数落 Redis（`mk:{uid}:{scene}:{yyyyMMdd}`，TTL 到次日 00:05）。**Redis 不可用时降级为"放行 + 日志"**，不因限流组件故障阻断交易（架构 §10.2）。

### 1.9 图片上传

```
POST /upload/image      Content-Type: multipart/form-data      field: file
→ { "url": "/mk/upload/2026/10/25/9f3c....jpg",
    "thumbUrl": "/mk/upload/2026/10/25/9f3c..._s.jpg",
    "width": 1080, "height": 1440, "size": 216834 }
```

- 服务端二次压缩：长边 ≤ 1080、质量 82；缩略图长边 ≤ 360（列表用）。**输出统一为 JPEG**
  （webp/png 都解码后重编码，PNG 透明区先铺白底——不铺就是黑块）。
- **按文件头判断真实格式**，不看扩展名；只接受 jpg/png/webp，**明确拒绝 SVG**（SVG 可内嵌
  `<script>`，按 image/svg+xml 渲染就是存储型 XSS）。
- **解码前先校验像素总数**（上限 2400 万）：5MB 的 PNG 可以解出 5 万×5 万，不拦就是 OOM 接口。
- 按 EXIF Orientation 转正：iPhone 竖拍的照片像素是横的，重编码会丢掉方向标记，不转正会全部躺倒。
- **返回相对路径**（`/mk/upload/...`），前端拼 `https://hyfastservice.com`；这样换域名/换 CDN 不用刷库。
- 按日期分目录；文件名为 UUID 前 12 位，不覆盖、不透传原始文件名（防路径穿越）。
- 单用户每日 100 张（代码常量，不做后台可配）。
- 上传与业务解耦：先传图拿 URL，提交商品时只传 URL 数组。**未提交的孤儿图**由每周日 03:00 的清理任务删除（>24h 且无引用）。

---

## 2. 模块与接口总览

| 模块 | 前缀 | 接口数 | 主责 |
| --- | --- | --- | --- |
| 认证与用户 | `/auth` `/user` | 9 | 微信登录、切校、资料、注销 |
| 学校 | `/schools` | 3 | 选校、搜索、定位推荐 |
| 商品 | `/products` `/categories` `/favorites` | 16 | 发布、编辑、上下架、标记售出、详情、搜索、收藏、分享 |
| 上传 | `/upload` | 1 | 图片 |
| 求购 | `/wanted` | 9 | 发布、广场、详情、联系、解决、关闭、重发 |
| 消息与提醒 | `/messages` `/subscriptions` | 10 | 消息中心、订阅、额度上报 |
| AI | `/ai` | 3 | 图生文、价格参考、额度 |
| 公共配置 | `/configs` | 1 | 客服、协议、开关下发 |
| 后台 | `/admin` | 30 | 6 个菜单 + 登录 + 日志 |

合计 **82 个操作**（后台 30 条在 §4.9 用表格压缩表达，C 端 52 条逐条给请求/响应）。路径条目 70 条（部分路径一个 URL 承载多个方法）。

> **v1.2 下线 33 个操作**：C 端 22 个（订单 11、支付 3、退款 5、结算 4、收款授权 4 中的非回调部分）+ 后台 11 个（订单/退款/结算/对账）。

---

## 3. 页面 → 接口映射

> 这是给前端开发的对照表。**任何页面的网络请求都必须出现在本表里**；本表没有的请求说明设计漏了，先补文档再写码。

| 页面 | 文件 | 进入时必调 | 交互触发 | 关联 FR |
| --- | --- | --- | --- | --- |
| P01 选校 | `p01-school-select.html` | `GET /schools`（分组+热门） | 搜索框 → `GET /schools?kw=`；点定位横幅 → `GET /schools/nearby`；点学校 → `PUT /user/school`（换 token） | FR-102/103/104/105 |
| P02 首页 | `p02-home.html` | `GET /products`、`GET /categories`、`GET /wanted/new-count` | 上滑 → `GET /products?cursor=`；下拉 → 重取首屏；点分类 → P03 | FR-301/302 |
| P03 分类 | `p03-category.html` | `GET /categories`、`GET /products?categoryId=` | 切分类/排序/筛选 → 重取（重置 cursor） | FR-302/304 |
| P04 搜索结果 | `p04-search.html` | `GET /products/search?kw=` | 上滑翻页；改排序/筛选 → `GET /products/search?kw=&sort=`；无结果 → 跳 P21（带 kw） | FR-303/304 |
| P04b 搜索空态 | `p04b-search-idle.html` | 无（历史读本地缓存） | 点历史词 → P04；点推荐分类 → P03 | FR-303 |
| P05 商品详情 | `p05-product-detail.html` | `GET /products/{id}` | 收藏 → `POST/DELETE /products/{id}/favorite`；联系卖家 → `GET /products/{id}/contact`（弹窗展示并复制）；分享 → `POST /products/{id}/share` | FR-207/210/905 |
| P13 发布闲置 | `p13-publish.html` | `GET /categories`、`GET /ai/quota` | 选图 → `POST /upload/image`；AI 帮我写 → `POST /ai/publish-suggest`；发布 → `POST /products`；编辑态 → `PUT /products/{id}` | FR-201/202/203/1001/1003/1004 |
| P14 我的发布 | `p14-my-listings.html` | `GET /products/mine?status=` | 上下架 → `POST /products/{id}/on-shelf` 或 `off-shelf`；标记售出 → `POST /products/{id}/sold`；删除 → `DELETE /products/{id}`；编辑 → P13 | FR-205/206/208 |
| P15 消息中心 | `p15-messages.html` | `GET /messages?type=`、`GET /messages/unread-count` | 进入详情 → `POST /messages/{id}/read`；全部已读 → `POST /messages/read-all` | FR-501/502/503/907 |
| P16 我的 | `p16-profile.html` | `GET /user/overview`、`GET /user/me` | 切校 → P01；各入口跳转 | FR-106/601 |
| P18 我的收藏 | `p18-favorites.html` | `GET /favorites` | 取消收藏 → `DELETE /products/{id}/favorite`；点卡片 → P05（失效置灰不跳） | FR-210/903 |
| P19 设置 | `p19-settings.html` | `GET /configs/public`、`GET /user/me` | 切校 → P01；提醒设置 → P23；注销 → `DELETE /user/account`；退出 → `POST /user/logout` | FR-602/108 |
| P20 求购广场 | `p20-wanted.html` | `GET /wanted?categoryId=` | 上滑翻页；点卡片 → P22；发布 → P21 | FR-802 |
| P21 发布求购 | `p21-publish-wanted.html` | `GET /categories` | 提交 → `POST /wanted`；从 P04 带入 kw、从 P22 带入分类与预算 | FR-801/806 |
| P22 求购详情 | `p22-wanted-detail.html` | `GET /wanted/{id}` | 我有去发布 → P13（预填）；联系 TA → `POST /wanted/{id}/contact`；标记已解决 → `POST /wanted/{id}/resolve`；重新发布 → `POST /wanted/{id}/republish` | FR-803/804/805 |
| P23 提醒设置 | `p23-alert-settings.html` | `GET /subscriptions`、`GET /subscriptions/settings` | 总开关 → `PUT /subscriptions/settings`；加/删关键词与分类 → `POST /subscriptions`、`DELETE /subscriptions/{id}`；订阅消息授权 → `POST /subscriptions/wx-quota` | FR-901/904 |
| P24 状态页 | `p24-states.html` | 无（纯组件） | 401 → 重新登录；空态/错误态复用各接口 `code` 与 `msg` | — |

**未在 UI 上出现但必须存在的接口**（否则功能不可用，编码时别漏）：

1. `POST /subscriptions/wx-quota` —— 一次性订阅额度必须由前端在授权成功后**回报**，后端无法感知用户在微信弹窗点了允许。
2. `GET /configs/public` —— 客服电话/邮箱、协议链接、AI 开关、单校默认模式开关 `multiSchoolEnabled` 与默认学校 `defaultSchool`（后台可配，硬编码会返工）。

> **页面口径（v1.2）**：原有的 24 页 UI 中，P06 确认订单、P07 支付成功、P07b 支付失败、P08 我的订单、P09/P10 订单详情、P11 上传凭证、P12 申请退款、P17 我的收入共 7 个页面（`p06`~`p12`、`p17`）随交易域整体下线，现小程序为 **17 页**。

---

## 4. 接口详述

编号规则：`API-<模块缩写><序号>`。每条给出：鉴权、对应 FR、请求、响应、主要错误码。**未列出的字段一律不返回**（不做"顺手多给两个字段"，防止前端依赖未定义契约）。

### 4.1 认证与用户

#### API-A01 微信登录
`POST /auth/login` · 免鉴权 · FR-101/603

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `code` | string | 是 | `wx.login` 返回 code，5 分钟内有效且只能换一次 |
| `agreementAccepted` | bool | 是 | 是否已勾选协议；`false` 直接返回 `1107`，不建号 |

```json
{ "token": "eyJhbGci...", "expiresIn": 604800,
  "user": { "id": "10023", "nickname": "安静的柠檬", "avatar": "", "hasPhone": false, "schoolId": null, "schoolName": null },
  "needSchool": true }
```

要点：
- **昵称自动生成**（2026-10-27）：微信已收回 `wx.getUserProfile`，无法静默获取真实微信昵称。首登建号时服务端随机生成「形容词+名词」昵称（如「安静的柠檬」）；既有账号昵称为空时，登录自动补齐并落库。用户后续可通过 `PUT /user/profile` 覆盖。
- `uk_openid` 冲突时**不做登录失败**，而是读到既有行继续签发（并发首登场景）。
- `needSchool=true` 时前端跳 P01；`schoolId` 已进 token，但**未选校的 token 仍签发**（`schoolId=null`），否则选校接口本身无法鉴权。
- 不在这里要手机号（FR-101 明确"不强制"）。
- `agreementAccepted=true` 时**同事务**写 `ct_user.agreement_version`（取 `mk.site.agreement.version`）与 `agreement_time=NOW()`，与 `POST /user/agreement` 共用同一个 `UserService.acceptAgreement()`，**不允许写两份逻辑**——协议留痕只留一处代码，出问题才好查。

错误：`1101` `1102` `1107`

#### API-A02 绑定手机号
`POST /auth/phone` · 需登录 · FR-401/416

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `code` | string | 是 | `getPhoneNumber` 的 `code`（新版手机号快速验证，非加密串） |

```json
{ "phoneTail": "8000", "token": "eyJhbGci..." }
```

- 服务端用 `code` 换手机号 → AES-256-GCM 加密存 `phone_cipher`，SHA-256(phone+`MK_PHONE_PEPPER`) 存 `phone_hash`，后 4 位存 `phone_tail`。**明文只在内存中存在一次，不落日志。**
- 返回新 token（补 `hasPhone` 声明），避免前端再用旧 token 判权限。
- ⚠️ `MK_PHONE_PEPPER` 一旦更换全部 `phone_hash` 失效，**不做轮换工具**（见 §7 待确认 3）。

错误：`1103` `1104`

#### API-A03 当前用户
`GET /user/me` · 需登录

```json
{ "id": "10023", "nickname": "小鱼", "avatar": "/mk/upload/...", "phoneTail": "8000",
  "wechat": "xy_nickname", "qq": "12345678",
  "school": { "id": 3, "name": "浙江大学", "shortName": "浙大" },
  "hasPhone": true, "createdAt": "2026-09-01 10:00:00", "soldCount": 12 }
```

`soldCount` = 已完成卖出单数（详情页"成交 N 单"用，服务端读 `ct_order` 计数，不冗余存用户表）。
`wechat` / `qq`（v1.7）：用户资料中心联系方式，发布/编辑商品时前端自动带入、后端缺项兜底。

#### API-A04 更新资料
`PUT /user/profile` · 需登录 · FR-106

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `nickname` | string | 否 | 2-20 字，空则回落"校园用户" |
| `avatar` | string | 否 | 必须是本系统上传返回的 URL（防外链） |
| `wechat` | string | 否 | 微信号，≤64 字；传 `null` 不改、传 `""` 清空（v1.7） |
| `qq` | string | 否 | QQ 号，5-12 位数字；传 `null` 不改、传 `""` 清空（v1.7） |

校验：`avatar` 前缀必须为 `/mk/upload/`，否则 `1001`。

#### API-A05 切换学校
`PUT /user/school` · 需登录 · FR-105

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `schoolId` | int | 是 | 必须是 `status=0` 的学校 |

```json
{ "token": "eyJ...新token", "school": { "id": 3, "name": "浙江大学", "shortName": "浙大" },
  "hasActiveOrder": true, "tip": "你有 1 个进行中的订单，不受切校影响" }
```

- 换校必须**重新签发 token**（`schoolId` 在 payload 里）。
- `hasActiveOrder` 用于 P01 的提示文案（FR-105），不阻断切校。
- 切校后服务端主动失效该校首页缓存键（`mk:feed:{schoolId}:*`）。

错误：`1201`

#### API-A06 我的页面汇总
`GET /user/overview` · 需登录 · FR-601

```json
{ "boughtCount": 3, "soldCount": 12, "publishedCount": 5, "pendingSettleAmount": "88.60",
  "unreadMessageCount": 2, "wantedActiveCount": 1 }
```

一次请求打完 4 个数据卡 + 红点，**避免首页发 5 个请求**（这一个是明确的聚合点，属于页面级需求，不是 BFF）。

#### API-A07 退出登录
`POST /user/logout` · 需登录

无请求体；服务端把 token 的 `jti` 写入 Redis 黑名单（TTL = 剩余有效期）。**不做服务端会话表**。

#### API-A08 注销账号
`DELETE /user/account` · 需登录 · FR-108

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `confirmText` | string | 是 | 必须等于 `"注销"`，二次确认 |

前置校验（任一命中即拒绝）：进行中订单（`trade_status in 0,1,2,5`）、未到账结算（`status in 0,1,2,4`）、处理中退款。

注销动作：`openid` 改写为 `del_{id}_{uuid}`（释放唯一键）、昵称→"已注销用户"、头像清空、`phone_cipher/phone_hash/phone_tail` 置 NULL、`status=2`；在售商品（`status=0`）批量下架为 `status=1`；**订单与商品行保留**（法定留存，且对方订单详情要能显示历史）。

错误：`1105` `1106`

#### API-A09 同意协议
`POST /user/agreement` · 需登录 · FR-603

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | string | 是 | 协议版本号，与 `configs/public` 返回的 `agreementVersion` 一致；不一致返回 `1001`（防前端缓存旧版本） |

```json
{ "agreementVersion": "v1.0", "agreedAt": "2026-10-25 20:31:55" }
```

落库：`UPDATE ct_user SET agreement_version=?, agreement_time=NOW() WHERE id=?`。

**为什么最终落库而不是 Redis**（v1.1 决策 D16）：

- 协议同意是**合规留痕**，要能举证"某用户在某个时间同意了哪个版本"。Redis 是缓存，清库/淘汰/换实例都会丢，丢了就无法证明用户同意过。
- 判定逻辑只比 `ct_user.agreement_version = mk.site.agreement.version`：不相等（含空串）即需重新同意。**不存"是否同意"布尔值**——布尔值在协议升版时必须批量刷新，必然会漏。
- `ct_config` 改版本号后，老用户下次进小程序弹协议；已同意新版本的用户不再打扰。改版本不需要发版、不需要跑 SQL。

### 4.2 学校

#### API-S01 学校列表
`GET /schools` · 免鉴权 · FR-103

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `kw` | string | 否 | 匹配 `name/short_name/pinyin`，≤20 字 |
| `province` | string | 否 | 省份筛选 |

```json
{ "groups": [ { "letter": "Z", "schools": [ { "id": 3, "name": "浙江大学", "shortName": "浙大", "city": "杭州", "isHot": true } ] } ],
  "hot": [ { "id": 3, "name": "浙江大学", "shortName": "浙大" } ],
  "total": 22 }
```

- 只返回 `status=0`；`groups` 按 `pinyin` 首字母分组，`hot` 取 `is_hot=1` 按 `sort`。
- 缓存 10 分钟（`mk:schools:list`），后台改学校后主动删键。

#### API-S02 定位推荐
`GET /schools/nearby` · 免鉴权 · FR-104

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `lat` `lng` | double | 是 | 用户授权后的坐标；拒绝授权则不调此接口 |

```json
{ "matched": true, "school": { "id": 3, "name": "浙江大学", "shortName": "浙大" }, "distanceKm": 1.2 }
```

- **只给建议，不自动选校**（`matched=true` 也需用户点击才调 `PUT /user/school`）。
- 匹配策略：`ct_school.city` 与逆地理城市一致 → 取 `is_hot` 优先；多所命中取 `sort` 最小。

#### API-S03 学校详情
`GET /schools/{id}` · 免鉴权

返回 `{ id, name, shortName, province, city, onSaleCount }`。`onSaleCount` 用于切校弹窗"该校在售 N 件"。

### 4.3 商品

#### API-P01 分类列表
`GET /categories` · 免鉴权 · FR-302

```json
{ "list": [ { "id": 25, "name": "服务", "icon": "service", "onSaleCount": 128 } ] }
```

只返回 `status=0`；`onSaleCount` 按 token 的 `schoolId` 统计（未选校时为 0）。缓存 5 分钟，键含 `schoolId`。

> 2026-11-17 分类调整为校园服务导向：启用分类 8 个（服务/跑腿/数码/图书/生活/美妆/宿舍好物/其他），旧分类「教材/考研/服饰/运动/乐器」停用（分类接口不再返回，存量商品迁移至图书/其他）。

#### API-P02 商品列表（首页/分类）
`GET /products` · 免鉴权（有 token 则个性化） · FR-301/302/304

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `categoryId` | int | 否 | 空=全部 |
| `sort` | enum | 否 | `NEW`（默认，按 `rank_time`）/`PRICE_ASC`/`PRICE_DESC` |
| `priceMin` `priceMax` | string | 否 | 元，两位小数；快捷区间由前端映射为此两参数 |
| `condLevels` | string | 否 | 逗号分隔，如 `NEW,LIKE_NEW` |
| `cursor` `limit` | string/int | 否 | §1.5 |
| `guestSchoolId` | int | 否 | **v1.2 游客参数**：仅无 token 时生效，指定浏览的学校；带 token 时忽略（以 token 为准） |

```json
{ "list": [ { "id": "1024", "title": "考研数学复习全书", "price": "45.00", "origPrice": "89.00",
    "cover": "/mk/upload/2026/10/25/a.jpg", "condLevel": "LIKE_NEW", "condText": "几乎全新",
    "schoolId": 3, "isFavorite": false, "rankTime": "2026-10-25 18:20:00" } ],
  "nextCursor": "eyJ0Ijoi...", "hasMore": true }
```

- 强制 `status=0` + 学校范围：**登录用户取 token.schoolId；游客取 `guestSchoolId` query 参数**（v1.2，无 token 时），两者都无则仍返回 `1007`。
- `isFavorite` 仅在带 token 时返回（批量查 `ct_favorite` 一次 `IN`，不 N+1）。
- `PRICE_DESC` 排序走 `(school_id,status,rank_time)` 索引会 filesort → 见 §6.1 偏差 4。

#### API-P03 搜索
`GET /products/search` · 免鉴权 · FR-303/304

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `kw` | string | 是 | 1-50 字；服务端过滤纯符号；`%` `_` 转义 |
| 其余 | — | 否 | 同 P02（`cursor/sort/priceMin/priceMax/condLevels`，含 v1.2 游客 `schoolId` 参数） |

响应同 P02，额外带：

```json
{ "kw": "数学", "total": 17, "suggestWanted": true }
```

`suggestWanted=true`（无结果时）→ 前端展示"发布求购"入口并带 `kw`。搜索历史**存本地**（`wx.setStorageSync`），不上服务端（FR-303 明确"本地 10 条"）。

#### API-P04 商品详情
`GET /products/{id}` · 免鉴权（跨校可看） · FR-207/209/305

```json
{ "id": "1024", "title": "考研数学复习全书", "description": "...", "price": "45.00",
  "origPrice": "89.00", "condLevel": "LIKE_NEW", "condText": "几乎全新",
  "categoryId": 1, "categoryName": "教材书籍",
  "images": [ { "url": "/mk/upload/.../a.jpg", "thumbUrl": ".../a_s.jpg", "width": 1080, "height": 1440 } ],
  "deliveryType": "MEET", "meetPlace": "紫金港校区图书馆西门",
  "status": "ON_SALE", "statusText": "在售",
  "viewCount": 128, "favoriteCount": 6, "isFavorite": false, "isOwner": false,
  "school": { "id": 3, "name": "浙江大学", "shortName": "浙大" },
  "crossSchool": false,
  "seller": { "id": "10023", "nickname": "小鱼", "avatar": "/mk/upload/...", "schoolName": "浙江大学", "joinedAt": "2026-09-01", "soldCount": 12 },
  "publishedAt": "2026-10-25 18:20:00",
  "buyBlockedReason": null }
```

关键规则：
- **`crossSchool` 由服务端判定**（`product.school_id != token.schoolId`），前端据此显示横幅与切校弹窗（FR-305）。
- `status != ON_SALE` 时 `contactBlockedReason` 给出原因（"已售出"/"已下架"），前端禁用「联系卖家」按钮。
- **不返回联系方式明文**。详情页「联系卖家」走 `GET /products/{id}/contact`（见 P05，需登录 + 频控）；平台不经手交易，联系方式即唯一成交入口。
- UV 统计：服务端写 Redis `mk:pv:{pid}:{uid}`（TTL 30min）去重，命中则异步 `+1`；**不阻塞响应**（FR-209）。
- 已删除/违规：返回 `2001`（前端展示"商品已下架或删除"）。

#### API-P05 查看卖家联系方式
`GET /products/{id}/contact` · 需登录 · FR-207

```json
{ "phone": "13800138000", "wechat": "fish_2026", "qq": "" }
```

- 这是**唯一**能拿到商品联系方式的接口，频控双维度（v1.9）：全局 200 次/日 + 单卖家 100 次/日（按联系人拆开，不同卖家不共用额度）。
- 不返回给卖家自己（`2003`）；商品失效返回 `2001`。
- 每次调用记 `1005` 计数键 `mk:contact:{uid}:{yyyyMMdd}`。

#### API-P06 收藏 / 取消收藏
`POST /products/{id}/favorite` · `DELETE /products/{id}/favorite` · 需登录 · FR-210/903

```json
{ "isFavorite": true, "favoriteCount": 7 }
```

- 重复收藏幂等（`uk_user_product` 冲突视为成功），返回当前状态。
- 收藏时写 `price_on_favorite = 当前价`（降价提醒基准）。
- 取消收藏同时**退订该商品的降价提醒**（同一行数据，删行即退订）。

#### API-P07 我的收藏
`GET /favorites` · 需登录 · FR-210

```json
{ "list": [ { "productId": "1024", "title": "...", "price": "39.00",
    "priceOnFavorite": "45.00", "cover": "/mk/upload/...", "status": "ON_SALE",
    "invalid": false, "invalidReason": null, "favoritedAt": "2026-10-20 10:00:00" } ],
  "nextCursor": null, "hasMore": false }
```

`invalid=true`（下架/售出/删除）时前端置灰不跳转（FR-210）。

#### API-P08 分享记录（曝光加权）
`POST /products/{id}/share` · 需登录 · FR-905/906

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `channel` | enum | 是 | `FRIEND` / `TIMELINE` / `COPY_LINK` |

```json
{ "boosted": true, "boostUntil": "2026-10-26 20:30:00", "remainTodayCount": 2 }
```

- 加权规则（**v1.1 修订**，早期草稿里的 `now + 2h` 已作废）：
  `rank_time = LEAST(create_time + mk.share.boost.cap.hours, GREATEST(rank_time, NOW()) + mk.share.boost.hours)`
  —— `GREATEST(rank_time, NOW())` 防止重复分享把时间往回拨（否则第二次分享反而降权）；
  `LEAST(create_time + cap)` 是累计上限，防长期霸榜。默认 `boost=24h` / `cap=48h`，与 PRD D 方案
  「分享成功可获 24h 加权曝光」一致。**不承诺具体位置**（文案规避）。
- 限次：**同一商品仅加权一次**（PRD D 方案原文"同一商品仅 1 次"，不是每天一次——否则卖家找几个
  同学各分享一次就等于买到置顶）、同一用户每日 `mk.share.daily.limit`（默认 3）次。
  超限返回 `boosted=false` + `code=0`（**不报错**，用户感知为"已分享"）；仍会写一条
  `ct_product_share` 记录供埋点，但不改 `rank_time`。
- 分享行为**不改变商品状态**（FR-906）。

#### API-P09 发布商品
`POST /products` · 需登录 · FR-201/202/203

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `title` | string | 是 | 2-40 字 |
| `description` | string | 是 | 10-1000 字 |
| `categoryId` | int | 是 | 启用分类 |
| `condLevel` | enum | 是 | 4 档 |
| `price` | string | 是 | > 0 且 ≥ 动态下限（`PRODUCT_PRICE_TOO_LOW` 带 `minPrice`） |
| `origPrice` | string | 否 | 仅当 > `price` 才展示（服务端不拒绝，展示时判断） |
| `images` | string[] | 是 | 1-9 个 URL，首图为封面 |
| `deliveryType` | enum | 是 | `MEET` / `PICKUP` |
| `meetPlace` | string | 条件 | `MEET` 必填 ≤50 字 |
| `contact` | object | 是 | `{ "phone": "...", "wechat": "...", "qq": "..." }` 至少 1 项（v1.7 缺项自动从用户资料兜底，见下） |
| `aiGenerated` | bool | 否 | 标记内容来源（仅埋点，不影响审核） |

```json
{ "id": "1024", "status": "ON_SALE", "rankTime": "2026-10-25 20:35:00" }
```

- 机审同步执行（敏感词 + 违禁品）；命中返回 `1009` + `data.words`，**不建商品**。
- `schoolId` **取自 token**，请求体不接受该字段（传了也忽略）。
- 事务内：插商品 → 插图片 → 若 `deliveryType=MEET` 校验地点非空。发布成功后**异步**触发：`WantedFacade.matchOnPublish()`（求购命中）+ `AlertFacade.onProductPublished()`（上新提醒）+ 分享加权初始化。
- 下限校验必须在下单前也做一次（防御后台改配置导致历史商品价格低于新下限）。
- **联系方式兜底（v1.7）**：`contact` 三项中未填的项，自动用当前用户资料补齐——手机号取已绑定手机号（密文解密，用户无需再填）；微信/QQ 取 `ct_user.wechat/qq`。补齐后仍全空（未绑手机号且资料无微信/QQ）才 `1001`。补齐后的微信/QQ **同步写回用户资料**（下次发布自动带入，`ct_user` 即资料中心）。

错误：`1001` `1007` `1009` `2005` `2008` `2011`

#### API-P10 编辑商品
`PUT /products/{id}` · 需登录（仅卖家） · FR-204

请求体同 P09（`images` 全量覆盖，缺省视为不变）。规则：
- 仅 `ON_SALE` / `OFF_SHELF` 可编辑，否则 `2006`。
- 编辑后**重新机审**；命中则 `1009` 且保持原内容（事务回滚）。
- 改价写 `rank_time` 不变（避免刷排名），但更新 `favorite.alert_base_price` 基准逻辑在提醒任务里按"上次提醒价"比较，不受影响。
- 联系方式兜底与 P09 相同（v1.7）：未传项自动从用户资料补齐并写回，前端编辑页无需再强制重填。

#### API-P11 上架 / 下架
`POST /products/{id}/on-shelf` · `POST /products/{id}/off-shelf` · 需登录（仅卖家） · FR-205

```json
{ "status": "OFF_SHELF", "statusText": "已下架" }
```

- 上架：`OFF_SHELF`/`SOLD → ON_SALE`（已售出也可重新上架），需重新机审（命中 `1009`）；同时刷新 `onsale_time` 与 `rank_time`。
- 下架：`ON_SALE → OFF_SHELF`；其他状态不可下架（`2009`）。
- 状态用 CAS：`UPDATE ... WHERE id=? AND seller_id=? AND status=?`，影响 0 行返回 `2009`。
- **v1.2 起不再校验最低可售价**：价格由买卖双方线下商定，平台不做资金门槛。

#### API-P12 删除商品
`DELETE /products/{id}` · 需登录（仅卖家） · FR-206

逻辑删除（`status=5`）。除 `DELETED` 外均可删除（`2007` 仅用于重复删除）。收藏用户列表显示"已失效"。

#### API-P13 我的发布
`GET /products/mine` · 需登录 · FR-208

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `status` | enum | 否 | `ON_SALE`/`OFF_SHELF`/`SOLD`，空=全部（不含 DELETED） |
| `cursor` `limit` | — | 否 | — |

```json
{ "list": [ { "id": "1024", "title": "...", "price": "45.00", "cover": "...", "status": "ON_SALE",
    "statusText": "在售", "viewCount": 128, "favoriteCount": 6,
    "actions": ["EDIT", "OFF_SHELF", "MARK_SOLD", "SHARE"] } ],
  "counts": { "ON_SALE": 3, "OFF_SHELF": 1, "SOLD": 8 }, "nextCursor": null, "hasMore": false }
```

`actions` 由服务端算，前端只按字符串渲染按钮，**不再判断状态机**。取值与状态的对应（v1.2 修订）：

| status | actions |
| --- | --- |
| `ON_SALE` | `EDIT` `OFF_SHELF` `MARK_SOLD` `SHARE` |
| `OFF_SHELF` | `EDIT` `ON_SHELF` `DELETE` |
| `SOLD` | `RELIST` `DELETE` |
| `VIOLATED` | `DELETE` |
| `DELETED` | 空数组 |

`counts` 的**三个键恒定存在**（`ON_SALE`/`OFF_SHELF`/`SOLD`，没有的给 `0`），前端 tab 角标直接读，不用判空。

#### API-P14 标记已售出
`POST /products/{id}/sold` · 需登录（仅卖家） · FR-205

```json
{ "status": "SOLD", "statusText": "已售出" }
```

- 状态流转：`ON_SALE`/`OFF_SHELF → SOLD`；其他状态返回 `2009`。
- 平台不感知真实成交，由卖家自行声明；标记后可通过 P11「上架」随时重新上架。
- 状态用 CAS：`UPDATE ... WHERE id=? AND seller_id=? AND status IN (0,1)`，影响 0 行返回 `2009`。

### 4.4 上传

#### API-U01 上传图片
`POST /upload/image` · 需登录 · FR-202

`multipart/form-data`，字段 `file`；≤5MB；jpg/png/webp；服务端压缩至长边 1080 + 生成 360 缩略图。

```json
{ "url": "/mk/upload/2026/10/25/9f3c1a.jpg", "thumbUrl": "/mk/upload/2026/10/25/9f3c1a_s.jpg",
  "width": 1080, "height": 1440, "size": 216834 }
```

- 校验真实文件头（magic number），不看扩展名；拒绝 SVG（XSS 风险）。
- 落盘路径 `/data/mk/upload/{yyyy}/{MM}/{dd}/`；同名冲突用 UUID。
- 上传成功**不代表已使用**，孤儿图由周日清理任务处理。

错误：`2101` `2102` `2103` `1005`

### 4.5 交易域（已下线）

> **v1.2 纯信息撮合改造**：订单（O01~O11）、支付（PY01~PY03）、退款（R01~R05）、结算（ST01~ST04）、收款授权（TA01~TA04）共 27 个 C 端接口与 11 个后台接口、对应 7 个页面已全部移除，**平台不经手资金**。
>
> 成交路径：`GET /products/{id}/contact` 取卖家联系方式 → 双方线下验货付款 → 卖家在「我的发布」点「标记已售出」（`POST /products/{id}/sold`）。
>
> 3xxx 错误码保留码值但不再返回（`ErrorCode.java` 已标注下线）；历史交易数据由 Flyway `V9__remove_trade_domain.sql` 删除。


### 4.6 求购

#### API-W01 求购广场
`GET /wanted` · 免鉴权 · FR-802

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `categoryId` | int | 否 | — |
| `cursor` `limit` | — | 否 | — |
| `guestSchoolId` | int | 否 | **v1.2 游客参数**：仅无 token 时生效；带 token 时忽略 |

```json
{ "list": [ { "id": "501", "title": "求一本《数据结构》严蔚敏版", "budgetMin": "20.00", "budgetMax": "40.00",
    "categoryName": "教材书籍", "condText": "不限", "publishAt": "2026-10-24 10:00:00",
    "remainDays": 14, "isMine": false } ],
  "nextCursor": "...", "hasMore": true }
```

只返回本校 `status=0` 且 `expire_time > now()`；`remainDays` 服务端算（前端不猜）。

#### API-W02 求购详情
`GET /wanted/{id}` · 免鉴权 · FR-803

```json
{ "id": "501", "title": "...", "description": "...", "budgetMin": "20.00", "budgetMax": "40.00",
  "categoryId": 1, "categoryName": "教材书籍", "condLevel": null, "condText": "不限",
  "deliveryType": "MEET", "status": "ACTIVE", "statusText": "有效",
  "expireAt": "2026-11-08 10:00:00", "remainDays": 14,
  "viewCount": 32, "contactCount": 5, "isMine": false,
  "publisher": { "id": "10023", "nickname": "小鱼", "avatar": "..." },
  "canContact": true, "contactTip": null }
```

- **不含联系方式**（要单独调 W04，做频控与计数）。
- `canContact=false` + `contactTip`（"今日查看次数已用完"）时前端按钮置灰。

#### API-W03 发布求购
`POST /wanted` · 需登录 · FR-801/806

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `title` | string | 是 | 2-40 字 |
| `categoryId` | int | 是 | — |
| `budgetMin` | string | 否 | ≥0.10 |
| `budgetMax` | string | 是 | ≥0.10 且 ≥ `budgetMin` |
| `condLevel` | enum | 否 | 空=不限 |
| `deliveryType` | enum | 是 | 默认 `MEET` |
| `description` | string | 否 | ≤200 字 |
| `contact` | object | 是 | 至少 1 项 |

```json
{ "id": "502", "expireAt": "2026-11-09 20:40:00", "status": "ACTIVE" }
```

机审同商品（`1009`）；`schoolId` 取 token；有效期 15 天。

#### API-W04 查看求购人联系方式
`POST /wanted/{id}/contact` · 需登录 · FR-803

```json
{ "phone": "13800138000", "wechat": "fish_2026", "qq": "", "remainTodayCount": 9 }
```

频控双维度（v1.9）：全局 200 次/日 + 单发布者 100 次/日（`4003`）；每次成功调用 `contact_count+1`（计入撮合统计）。不返回给自己（`4004`）。

#### API-W05 标记已解决
`POST /wanted/{id}/resolve` · 需登录（仅发布人） · FR-803

`{ "status": "RESOLVED", "resolveAt": "..." }`；标记后广场不再展示。

#### API-W06 关闭求购
`POST /wanted/{id}/close` · 需登录（仅发布人） · FR-804

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `reason` | string | 否 | ≤100 字，写 `close_reason` |

#### API-W07 重新发布
`POST /wanted/{id}/republish` · 需登录（仅发布人） · FR-804

复制原内容生成**新**求购（新 id、新 15 天有效期），原单保持"已过期"。返回新 id。

#### API-W08 我的求购
`GET /wanted/mine` · 需登录 · FR-601

同上列表结构，含全部状态（有效/已解决/已过期/已关闭），`actions` 服务端算（`resolve`/`close`/`republish`）。

#### API-W09 求购角标
`GET /wanted/new-count` · 免鉴权 · FR-301

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `guestSchoolId` | int | 否 | **v1.2 游客参数**：仅无 token 时生效；带 token 时忽略 |

本校近 7 天新增有效求购数；游客无 token 时按 `guestSchoolId` 参数统计，两皆无返回 0。

```json
{ "weekNewCount": 12 }
```

本校近 7 天新增有效求购数；缓存 5 分钟（键含 `schoolId`）。

### 4.7 消息、订阅与提醒

#### API-M01 消息列表
`GET /messages` · 需登录 · FR-501/502

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `type` | enum | 否 | `TRADE`/`SYSTEM`/`ALERT`；空=全部 |
| `cursor` `limit` | — | 否 | 默认 20 |

```json
{ "list": [ { "id": "9001", "type": "TRADE", "title": "你的订单已支付", "content": "买家已付款，请尽快交付",
    "bizType": "ORDER", "bizId": "1099", "targetPath": "/pages/p10-order-detail-seller?orderNo=CM...",
    "isRead": false, "createdAt": "2026-10-25 20:33:10" } ],
  "nextCursor": null, "hasMore": false }
```

`targetPath` 由服务端拼（`bizType`+`bizId` 映射），**失效目标返回 `null`**，前端只展示文案不跳转（FR-907）。

**私密留言（v1.5）**：`bizType=PRODUCT_MESSAGE` 的 `targetPath` 额外带 `msg=<消息id>`（如 `/pages/product-detail/index?id=88037&msg=56`），小程序商品详情页收到 `msg` 参数后**自动打开留言弹层并滚动定位到该条留言**，形成「消息中心点击 → 详情页直接看到留言」的闭环。

#### API-M02 未读数
`GET /messages/unread-count` · 需登录 · FR-503

```json
{ "total": 5, "byType": { "TRADE": 3, "SYSTEM": 1, "ALERT": 1 } }
```

`total>99` 由前端显示"99+"。

#### API-M03 单条已读
`POST /messages/{id}/read` · 需登录 · FR-501

返回 `{ "unreadTotal": 4 }`（省一次请求）。

#### API-M04 全部已读
`POST /messages/read-all` · 需登录 · FR-501

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `type` | enum | 否 | 空=全部类型 |

#### API-M05 订阅列表
`GET /subscriptions` · 需登录 · FR-901

```json
{ "settings": { "enabled": true, "wxEnabled": { "PRICE_DROP": true, "WANTED_HIT": false } },
  "keywords": [ { "id": "11", "keyword": "考研数学", "schoolId": 3 } ],
  "categories": [ { "id": "12", "targetId": 1, "name": "教材书籍" } ],
  "limits": { "keywordMax": 10, "categoryMax": 10 } }
```

#### API-M06 新增订阅
`POST /subscriptions` · 需登录 · FR-901/902

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `type` | enum | 是 | `KEYWORD` / `CATEGORY` |
| `keyword` | string | 条件 | `type=KEYWORD` 必填，2-20 字 |
| `targetId` | int | 条件 | `type=CATEGORY` 必填，分类 ID |

```json
{ "id": "13", "type": "KEYWORD", "keyword": "机械键盘" }
```

上限各 10（`5002`）；重复订阅返回既有行（`code=0`，不报 5003）。

#### API-M07 删除订阅
`DELETE /subscriptions/{id}` · 需登录

**收藏降价订阅不在此列表**（它由收藏行为隐式创建/删除，见 P06）。

#### API-M08 提醒设置（读 / 写）
`GET /subscriptions/settings` · `PUT /subscriptions/settings` · 需登录 · FR-901/904

`PUT` 请求体：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `enabled` | bool | 是 | 关闭后所有**订阅类**提醒停发（订单类系统消息不受影响） |

`GET` 响应（免打扰时段与日上限由服务端下发，小程序不硬编码）：

```json
{ "enabled": true, "quietStart": "22:00", "quietEnd": "08:00", "dailyLimit": 3 }
```

- 写库：`UPDATE ct_user SET alert_enabled=? WHERE id=?`（v1.1 决策 D16）。
- **为什么落库不落 Redis**：Redis 清库或换实例会让"用户关掉的提醒自己又开了"，这是用户当场能感知的体验事故，而成本只是一列。
- 推送前必须查 `ct_user.alert_enabled`，**且只对订阅类模板生效**（`NEW_PRODUCT`/`PRICE_DROP`/`WANTED_HIT`）；`PAY_SUCCESS`/`TO_CONFIRM`/`REFUND_RESULT`/`SETTLE_ARRIVE` 属交易通知，总开关关掉也必须发——否则买家收不到"该确认收货了"，会变成资金纠纷。
- 原设计的 `wxEnabled`（按模板粒度开关）**已删除**：P23 只有一个总开关，没有模板级 UI，留着就是永远为空的死字段。真要做细粒度，届时扩 `ct_subscription`，别给 `ct_user` 堆 JSON。

#### API-M09 订阅额度上报
`POST /subscriptions/wx-quota` · 需登录 · FR-505

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `templateKey` | enum | 是 | `PAY_SUCCESS`/`TO_CONFIRM`/`REFUND_RESULT`/`SETTLE_ARRIVE`/`NEW_PRODUCT`/`PRICE_DROP`/`WANTED_HIT` |

`ct_wx_quota.remain_cnt + 1`（`uk_user_template` 冲突则 `UPDATE ... remain_cnt=remain_cnt+1`）。

```json
{ "templateKey": "PRICE_DROP", "remainCount": 2 }
```

**为什么必须由前端报**：一次性订阅的"用户点了允许"只有客户端知道，服务端只能收到微信的发送结果，无法反推额度。

#### API-M10 私密留言·线程
`GET /products/{id}/messages?peerId={peerId}&afterId={afterId}` · 需登录 · v1.5（v1.6 增加 peerId，v1.9 增加 afterId）

返回**与该对端**双方往来的留言（时间正序，天然成对话流）；`afterId` 传上次最后一条消息 id 时只返回更新的消息（实时轮询增量，v1.9 方案 A）：

```json
{ "list": [ { "id": "8001", "fromUserId": "12", "content": "还在吗？可以便宜点吗",
    "isMine": false, "isRead": false, "createdAt": "2026-10-28 10:00:00" } ],
  "unread": 1 }
```

- `peerId`：会话对端用户 ID（买家=卖家 ID；卖家=选中买家 ID），必填。
- `afterId`：可选，只返回 `id > afterId` 的行；不传返回全量。
- 数据边界：只返回 `(user_id=我 AND from_user_id=peer) OR (user_id=peer AND from_user_id=我)` 的行，第三方看不到。
- 商品不存在或已删除回 `2001`。
- `isMine` 由服务端算好（`fromUserId == 当前用户`），前端决定气泡左右。
- `unread` = **该会话内**我收到的未读条数（我发出的不计）。

#### API-M13 私密留言·会话列表
`GET /products/{id}/messages/sessions?focusMsgId={msgId}` · 需登录 · v1.6

按「对端」分组返回该商品下的会话列表（卖家=多个买家各一会话；买家=与卖家单会话），按最后消息时间倒序：

```json
{ "list": [ { "peerId": "18", "peerNick": "阿强", "peerAvatar": "/mk/upload/xx.png",
    "lastContent": "还在卖吗？", "lastTime": "2026-10-28 12:00:00", "unread": 2 } ],
  "focusPeerId": null }
```

- `peerId` 分组键：`from_user_id=我` 时取 `user_id`，否则取 `from_user_id`；系统消息（`from_user_id=0`）不参与。
- `peerNick` / `peerAvatar` 取 `ct_user`；`lastContent` / `lastTime` 为对端最近一条；`unread` = 该会话内我收到的未读。
- `focusMsgId`（可选）：消息中心跳入定位用，服务端按该消息行反查对端并返回 `focusPeerId`（消息非本人或不属于本商品时为 `null`）。
- 商品不存在或已删除回 `2001`。

#### API-M11 私密留言·发送
`POST /products/{id}/messages` · 需登录 · v1.5

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `content` | string | 是 | trim 后 1-200 字 |

- 仅买家可发：卖家发自己商品回 `2003`。
- 仅商品**在售**可发：已下架/已售出/违规回 `2001`「商品已下架，无法留言」。
- 内容过机审，命中回 `1009`（`data.words` 供前端标红）。
- 限流：同一商品每用户每日 5 条，超限回 `1005`「今日留言已满 5 条」。
- 入库：`user_id=卖家`（收件人）+ `from_user_id=买家`（发件人），标题「你的商品收到新留言」，会出现在卖家消息中心（M01）。

#### API-M12 私密留言·回复
`POST /messages/{id}/reply` · 需登录 · v1.5

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `content` | string | 是 | trim 后 1-200 字 |

- 仅**接收方**可回复：校验 `user_id=我`，且 `from_user_id` 必须 >0（平台系统消息回 `5001`「系统消息不可回复」）。
- 入库方向与 M11 相反：`user_id=买家` + `from_user_id=卖家`，标题「对方回复了你的留言」。
- 回复后买家未读数 +1（M02），买家入口条/消息中心可见红点。

### 4.8 AI 发布助手

#### API-AI01 图生文建议
`POST /ai/publish-suggest` · 需登录 · FR-1001/1003/1005

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `imageUrl` | string | 是 | 必须先上传的**相对路径**（`/mk/upload/...`）。服务端从 `cm.upload.base-dir` 读同一文件转 base64 内联给多模态模型**真识图**；路径不在上传前缀内/文件读不到则**不调模型**，直接返回 `recognized=false`（不再退回纯文本生成，避免凭空编造） |
| `categoryId` | int | 否 | 已知分类则提升准确率 |
| `categoryName` | string | 否 | 分类中文名，写进 prompt（`categoryId` 不下发给模型） |
| `titleDraft` | string | 否 | 用户已输入的标题 |
| `condLevel` | string | 否 | 成色中文名（全新/几乎全新/轻微使用/明显使用），避免模型瞎编成色 |
| `deliveryType` | string | 否 | `MEET` 面交 / `EXPRESS` 快递，写进描述上下文 |
| `meetPlace` | string | 否 | 面交地点，仅 `MEET` 时有值 |

```json
{ "title": "九成新《高等数学》同济第七版 上册", "description": "自用一学期，...",
  "categoryId": 1, "categoryName": "教材书籍", "condLevel": "LIKE_NEW",
  "priceMin": 12, "priceMax": 25, "riskLevel": "SAFE", "riskReason": null,
  "recognized": true, "source": "AI", "fallbackReason": null, "disclaimer": "AI 生成，请核对后发布" }
```

- **`recognized`（V1.1 新增，必有）**：`true` 才表示 `title/description/categoryId/condLevel/priceMin/priceMax` 可用于预填；`false` 时这些字段全为 `null`，`riskLevel=SAFE`，小程序必须提示「无法识别上传的图片，请手动填写」且**不得预填模板文案**。
  - `recognized=false` + `source=AI`：模型判断图片不是可转让的商品实物（屏幕截图、聊天记录、文档、海报、插画、风景、人物自拍等），`fallbackReason=图片不是可转让的商品实物`，记一次成功调用。
  - `recognized=false` + `source=RULE`：AI 不可用（总开关关闭/超时/调用失败/解析失败/返回不完整/图片读取失败），`fallbackReason` 为原因；图片读取失败与总开关关闭不调模型也不写 `ct_ai_log`/不占额度。
- 模型 `doubao-seed-2.0-mini`（Coding Plan，`thinking.type=disabled`）：纯文本约 0.8s、带图约 1.5s；请求超时 **12s**（`AI_TIMEOUT_MS` 可配）。**任何失败都仍返回 200**（FR-1003：不阻断发布），用户手填后可直接发布。
- 长度口径：标题 ≤40 字、描述 30-150 字；**超长只截断不丢弃**（旧实现超长即整条降级模板，用户体感「AI 写了句废话」）。
- 输出做违禁词校验（FR-1005），命中返回 `riskLevel=BLOCK`（不回显敏感词）。
- 每日 20 次（`6002`）；写 `ct_ai_log`（耗时为 0 的降级也记，`fallback=1`）。

错误：`6001` `6002` `6003`

#### API-AI02 价格参考
`GET /ai/price-reference` · 需登录 · FR-1002

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `categoryId` | int | 是 | — |
| `kw` | string | 否 | 标题关键词，用于相似匹配 |

```json
{ "available": true, "median": "42.00", "min": "30.00", "max": "68.00", "sampleCount": 12, "windowDays": 90 }
```

- 数据源：本校同分类 + 标题相似（`LIKE`）的近 90 天 `status=3`（已售出）订单。
- `sampleCount < 5` → `available=false` + 文案（**不得编造**，FR-1002 硬要求）。
- 统计口径每 6 小时批量算一次，写 Redis（`mk:price:{schoolId}:{catId}`），不实时扫订单表。

#### API-AI03 AI 额度
`GET /ai/quota` · 需登录 · FR-1004/1006

```json
{ "enabled": true, "remainToday": 17, "dailyLimit": 20 }
```

`enabled=false` → 前端隐藏入口（P13 不显示"AI 帮我写"）。

### 4.9 管理后台

统一前缀 `/admin`，除 `POST /admin/login` 外均需 `scope=admin`。所有写操作**必须**写 `ct_admin_log`（操作前后的 JSON 快照 + IP + UA，FR-710）。

> v1.2 删除原 AD18~AD28 共 11 个交易域接口（订单/退款/结算/对账），编号保留不重排；管理端菜单同步收敛为 工作台 / 学校 / 分类 / 商品审核 / 求购 / 参数 / 日志（+ 管理员、角色）。

| 编号 | 方法与路径 | 说明 | FR |
| --- | --- | --- | --- |
| API-AD01 | `POST /admin/login` | 账号密码登录 → `{token, admin, menus, perms}`；连错 5 次锁 15 分钟（Redis） | 701 |
| API-AD02 | `POST /admin/logout` | 退出，token 入黑名单 | 701 |
| API-AD03 | `GET /admin/me` | 当前管理员 + 菜单 + 按钮权限码 | 701 |
| API-AD04 | `GET /admin/schools` | 列表（含关联用户/商品数）；`page/pageSize` | 702 |
| API-AD05 | `POST /admin/schools` | 新增 | 702 |
| API-AD06 | `PUT /admin/schools/{id}` | 修改 | 702 |
| API-AD07 | `DELETE /admin/schools/{id}` | 删除；有关联数据则 `1003`（只能停用） | 702 |
| API-AD08 | `GET /admin/categories` | 列表（含在售数） | 703 |
| API-AD09 | `POST /admin/categories` | 新增 | 703 |
| API-AD10 | `PUT /admin/categories/{id}` | 修改 | 703 |
| API-AD11 | `DELETE /admin/categories/{id}` | 有在售商品则 `1003`（只能停用） | 703 |
| API-AD12 | `GET /admin/products` | 筛选：`schoolId/categoryId/status/kw/sellerId/dateRange` | 704 |
| API-AD13 | `GET /admin/products/{id}` | 详情（含图片、卖家、浏览/收藏数） | 704 |
| API-AD14 | `POST /admin/products/{id}/approve` | 审核通过（抽检场景，从不需审 → 在售） | 704 |
| API-AD15 | `POST /admin/products/{id}/reject` | 驳回，`reason` 必填 | 704 |
| API-AD16 | `POST /admin/products/{id}/off-shelf` | 强制下架，`reason` 必填 | 704 |
| API-AD17 | `POST /admin/products/{id}/restore` | 恢复上架 | 704 |
| API-AD29 | `GET /admin/wanted` | 求购列表筛选 | 807 |
| API-AD30 | `GET /admin/wanted/{id}` | 求购详情 + 撮合统计 | 807 |
| API-AD31 | `POST /admin/wanted/{id}/off-shelf` | 强制下架，`reason` 必填 | 807 |
| API-AD32 | `GET /admin/configs` | 参数列表（分页 + 键搜索） | 708 |
| API-AD33 | `PUT /admin/configs/{key}` | 修改值；**不允许新增键**（键不存在 → `9004`） | 708 |
| API-AD34 | `GET /admin/dashboard/overview` | 今日/7 日/30 日核心指标 + 待办卡 | 709 |
| API-AD35 | `GET /admin/dashboard/trend` | 折线数据（`metric` + `range` + `schoolId`） | 709 |
| API-AD36 | `GET /admin/logs` | 操作日志检索（`adminId/action/targetType/dateRange`） | 710 |
| API-AD37 | `GET /admin/admins` | 管理员列表 | 701 |
| API-AD38 | `POST /admin/admins` | 新增管理员（指定角色与数据范围） | 701 |
| API-AD39 | `PUT /admin/admins/{id}` | 修改（含启停） | 701 |
| API-AD40 | `GET /admin/roles` | 角色与权限码 | 701 |
| API-AD41 | `PUT /admin/roles/{id}` | 修改角色权限（`perm_json`） | 701 |

**数据范围强制**：`dataScope=SCHOOL` 的管理员，所有列表查询自动追加 `school_id = admin.schoolId`，**在 Mapper 层统一拼接**（`@DataScope` 注解 + 拦截器），不允许各 Service 自己判断——这是最容易出越权的地方。

`PUT /admin/configs/{key}` 的键白名单来自 `sql/data.sql` 的 42 条初始参数，改值前校验 `value_type` 与范围（如费率 ∈ [0,1]），并**禁用新增**（键表见 §6.2）。改 `mk.site.agreement.version` 需二次确认弹窗（等于全量用户重认协议）。

---

## 5. 关键链路时序

### 5.1 登录与选校（首次进入）

```mermaid
sequenceDiagram
    autonumber
    participant MP as 小程序
    participant BE as mk-backend
    participant WX as 微信 openapi
    participant DB as MySQL
    MP->>BE: POST /auth/login {code, agreementAccepted:true}
    BE->>WX: GET /sns/jscode2session?js_code=code
    WX-->>BE: openid, session_key
    BE->>DB: SELECT * FROM ct_user WHERE openid=?
    alt 不存在
        BE->>DB: INSERT ct_user(openid, status=0, school_id=NULL)
    end
    BE->>DB: UPDATE last_login_time
    BE-->>MP: JWT(uid, schoolId=null, exp=7d) + needSchool=true
    MP->>BE: GET /schools
    BE-->>MP: 分组学校 + 热门
    MP->>BE: PUT /user/school {schoolId:3}
    BE->>DB: UPDATE ct_user SET school_id=3
    BE->>BE: 失效 mk:feed:3:* 缓存
    BE-->>MP: 新 JWT(schoolId=3) + school
    MP->>MP: 覆盖本地 token，进首页
```

**要点**：`schoolId` 进 token，所以**选校必须返回新 token**；否则后续接口仍报 `1007`。这是最容易漏的一步。

### 5.2 发布 → 联系卖家 → 线下成交 → 标记售出

```mermaid
sequenceDiagram
    autonumber
    participant S as 卖家
    participant B as 买家
    participant BE as mk-backend
    participant DB as MySQL
    S->>BE: POST /products {title, price, images, contact}
    BE->>BE: 机审 + 图片校验
    BE->>DB: INSERT ct_product(status=0 在售) + ct_product_image
    BE-->>S: id + status=ON_SALE
    B->>BE: GET /products/{id}
    BE-->>B: 详情（不含联系方式）
    B->>BE: GET /products/{id}/contact
    BE->>DB: 频控计数 mk:{uid}:product-contact:{yyyyMMdd}
    BE->>DB: INSERT ct_contact_view(biz_type=PRODUCT)
    BE-->>B: {phone, wechat, qq}
    Note over B,S: 双方线下验货、自行商定价格与交付，平台不介入资金
    S->>BE: POST /products/{id}/sold
    BE->>DB: UPDATE ct_product SET status=3 WHERE id=? AND seller_id=? AND status IN (0,1)
    BE-->>S: SOLD / 已售出
```

**要点**：联系方式是唯一成交入口，必须登录且受每日配额限制（全局 `mk.product.contact.daily.limit` 200 次/日 + 单卖家 `mk.product.contact.per.seller.daily.limit` 100 次/日）；平台不感知真实成交，`SOLD` 只是卖家声明，可随时经 `POST /products/{id}/on-shelf` 重新上架。


### 5.3 AI 发布助手（失败不阻断）

```mermaid
sequenceDiagram
    autonumber
    participant MP as 小程序
    participant BE as mk-backend
    participant AI as 大模型(OpenAI 兼容)
    MP->>BE: POST /upload/image (压缩图 ≤500KB)
    BE-->>MP: url
    MP->>BE: POST /ai/publish-suggest {imageUrl}
    BE->>BE: 校验开关/日限额(Redis)
    alt 已关闭
        BE-->>MP: 6001（前端隐藏入口，一般到不了）
    end
    BE->>AI: chat/completions (超时 6.5s, thinking disabled)
    alt 成功
        AI-->>BE: JSON {title, description, categoryId}
        BE->>BE: 违禁词 + 型号正则校验
        BE->>BE: INSERT ct_ai_log(success=1, fallback=0)
        BE-->>MP: source=AI + disclaimer
    else 超时 / 报错 / 类型异常
        BE->>BE: 规则模板（按分类）
        BE->>BE: INSERT ct_ai_log(success=0, fallback=1)
        BE-->>MP: 200 + source=RULE + fallbackReason
    end
    MP->>MP: 填充表单（可编辑），用户改完再发布
```

**教训直接搬过来**（原项目踩过）：模型可能把金额返成数字、字段返 `null`，**必须在入口做类型归一化**，否则整条响应被校验打回 → 被 `except` 吞掉 → 用户看到"没反应"。降级路径必须与 AI 路径**一起测**。

---

## 6. 与上游文档的偏差与取舍

设计过程中发现若干处需要显式说明的地方。**偏差不是错误，但必须留痕**，否则阶段 6、7 会反复。v1.2 已删除 4 条随交易域下线的条目（服务费展示、支付参数内联、结算列表排序、订单 CSV 导出），剩余条目编号保持不变。

### 6.1 偏差清单

| # | 偏差 | 原因 | 处理 |
| --- | --- | --- | --- |
| 3 | 新增商品联系方式接口 `GET /products/{id}/contact` | PRD 只规定求购 10 次/日，商品详情页 UI 里"联系卖家"必须有出处 | 已确认 **20 次/日**，并配置化为 `mk.product.contact.daily.limit`（与求购侧同一套机制，不再有代码常量） |
| 4 | 价格排序（`PRICE_ASC/DESC`）会产生 filesort | 现有索引 `(school_id,status,rank_time)` 不含 `price`；加 `(school_id,status,price)` 需评估写入成本 | v1 接受（单校在售千级，filesort 万行内 <5ms）；单校 >5000 件时再加索引 |
| 6 | 提醒总开关、协议同意状态**落库 `ct_user`** | 决策 D16：Redis 是缓存，清库/淘汰即丢；协议同意属合规留痕，必须可举证 | 新增 `alert_enabled` / `agreement_version` / `agreement_time` 三列（`sql/migrate/20261025_v1.1_*.sql`，幂等） |
| 8 | openapi.yaml 的 `servers.url` 含 `/mk/api` | 网关前缀在 nginx 层 | 代码生成时 `--base-path` 置空，避免路径双写 |
| 9 | 删除 `PUT /subscriptions/settings` 的 `wxEnabled` | P23 只有一个总开关，模板级开关既无 UI 也无数据来源 | 请求体只留 `enabled`；未来要做细粒度就扩 `ct_subscription`，不给 `ct_user` 堆 JSON |

### 6.4 阶段 6 实现期的偏差（2026-10-25 落地时新增）

> v1.2 删除原 21~31、33~36、44 共 19 条交易域偏差（订单号生成、并发下单幂等、支付回调、超时关单、结算转账、退款仲裁等），其余条目编号保持不变。

| # | 偏差 | 原因 | 处理 |
| --- | --- | --- | --- |
| 10 | 学校列表 / 分类列表**未做 Redis 缓存**（原定 `mk:schools:list` 10 分钟、分类 5 分钟） | 学校 22 行、分类个位数，走覆盖索引实测 <1ms；加缓存要额外处理"后台改数据 → 删键 → 多实例失效"，此时收益为负 | `SchoolService` / `CategoryService` 内部不加缓存，接口不变；等单校量级上千或 QPS 成为瓶颈时在 Service 内换实现 |
| 11 | `GET /schools/nearby`（API-S02）**本期未实现** | 匹配策略依赖"逆地理编码得到城市"，涉及地图服务选型与地图数据合规，不是纯后端工作 | 先不做；P01 的定位横幅降级为"点城市手选"，接口返回 `1004` 前先与前端确认 |
| 12 | `POST /auth/phone`（API-A02）**本期未实现** | 除 `code2session` 外还需新增手机号 AES-256-GCM 加密密钥（现有 `.env` 无此键），且"密钥放哪里、怎么轮换"是要单独决策的事 | 接口暂不暴露（404）；`hasPhone=false` 时前端不展示手机号入口。实现时需同时加 `MK_PHONE_AES_KEY` 与密钥管理说明 |
| 13 | `GET /user/overview`（API-A06）、`DELETE /user/account`（API-A08）**本期未实现** | A06 的 4 个计数跨订单/收藏/消息三域，A08 要校验进行中订单与未到账结算——这些模块都还不存在，现在写只能返回假结论 | A06 不暴露；A08 已挂路由但固定返回 `1001`「注销功能即将开放」，避免前端误以为成功 |
| 14 | 计数字段（`onSaleCount` / `soldCount` / `expiresIn` / `total` / 上传 `size`）一律用 `int` 而非 `long` | `JacksonConfig` 全局把 `Long` **与 `Long.TYPE`** 都序列化成字符串（BIGINT 主键防 JS 精度丢失），计数用 long 会变成 `"0"`，前端 `count > 0` 判断直接失效 | 见 §8.3 第 4 条硬约束；VO 里只有 `id` 类字段用 `Long`。**已由真库冒烟实测暴露并修正**：`SearchResult.total` 曾返回 `"3"` |
| 15 | 金额类型 `BigDecimal` **全局序列化为字符串**（两位小数） | §1.6 早就要求 `"45.00"`，但 Jackson 默认把 `BigDecimal` 输出成 JSON number，出现 `89.0` / `45.0`，前端 `toFixed` 漏一处就与页面其它金额不齐；number 参与计算还会引入浮点误差 | `JacksonConfig.MoneySerializer` 统一 `setScale(2, HALF_UP).toPlainString()`。**影响**：`/api/health` 回显的费率也变成字符串（内部接口，可接受）；未来若某处需要 number 型小数，别用 `BigDecimal` |
| 16 | 商品图片的 `width` / `height` 返回 `null` | P09 契约里 `images` 是 `string[]`（只有 URL），服务端拿不到原始尺寸；要补就得在上传时把宽高记进 `ct_product_image`，但那需要前端把 `upload` 返回的宽高一起提交，等于改契约 | 详情页 `images[].width/height` 为 `null`，前端用默认宽高比占位（列表用 `thumbUrl`，不受影响）。要精确占位就升级契约，把 `images` 改成对象数组 |
| 17 | 机审为**内置违禁词表**，未接微信内容安全接口 | 接 `msgSecCheck`/`mediaCheckAsync` 要 AppSecret 调额度、处理异步回调、加人工复审队列，是独立决策而非编码档能顺手做的 | 词表在 `ContentGuard`（约 40 条，只放明确该拦的，模糊词如"烟/酒/刀"一律不放，避免误杀）；匹配前做去空白/去符号/全角转半角/去零宽，堵住"枪 支""枪\\u200B支"这类绕过。命中返回 `1009` + `data.words`，**文案不回显违禁词** |
| 18 | 未登录访问商品详情**不累加浏览数** | UV 去重键是 `mk:pv:{pid}:{uid}`，匿名访问没有 uid 可做去重，直接计数会被爬虫刷到数字失真 | 详情接口对匿名请求跳过 UV 统计；已登录用户 30 分钟内重复进入只算一次，+1 走异步线程池（队列满则丢弃，不阻塞响应） |
| 19 | 上传接受 `webp` 但**统一转存为 jpg** | JDK 自带 `ImageIO` 不认 webp（安卓分享图常是 webp，不装依赖就只能拒收）；而目录里混多格式会让 nginx 的 content-type 与缓存策略都要额外配 | 引入 `com.twelvemonkeys.imageio:imageio-webp`（只读）解码后统一编码成 JPEG。同时引入 `metadata-extractor` 读 EXIF Orientation——**不按它转正，iPhone 竖拍的照片会全部躺倒**，这个 bug 只有真机拍照才复现 |
| 20 | 图片解码前先校验**像素总数**（上限 2400 万） | 5MB 的 PNG 可以解出 5 万×5 万（约 10GB 内存），`-Xmx512m` 下一个请求就能打死进程——这是压缩炸弹，不是理论风险 | `ImageProcessor` 先用 `ImageReader.getWidth/getHeight`（只读文件头）判断，超限返回 `1001` "图片尺寸过大"；不这么做的话「限制 5MB」形同虚设 |
| 32 | 联系方式查看留痕**独立成 `ct_contact_view` 表**（`biz_type` + `biz_id`），不写进订单日志 | 「谁看了谁的号码」不是状态流转，也不该出现在双方可见的时间线上（知道对方刚看过自己号码易引发骚扰）；但争议举证又必须有据可查。用 `biz_type`（ORDER/WANTED）为档 6 求购复用 | `V3__contact_view.sql` 迁移建表；O07 每次查看写一行，留痕失败只记 ERROR 不拦用户（号码已解出，报错无收益） |
| 37 | 求购**无资金、无回调**，只有「联系方式查看」一道频控（10 次/日） | 求购是「买家想买」的轻量供给，没有下单支付，唯一的隐私边界就是联系方式 | `WantedService.contact` 用 `RateLimiter`（`wanted-contact` 场景）+ 留痕 `ct_contact_view(biz_type=WANTED)` + `contact_count+1` 计入撮合统计。查看自己返回 `4004`，已失效返回 `4002` |
| 38 | 求购 `GET /wanted` 与 `GET /wanted/{id}` **免鉴权**（`@PublicApi` + `@CurrentUser(required=false)`），未登录也能逛 | 契约 W01/W02/W09 标「免鉴权」；求购广场要能吸引未登录用户浏览。但「是否本人」判断在未登录时恒 false | 广场/详情/角标免鉴权；发布/联系/解决/关闭/重发/我的需登录。`isMine` 由 `@CurrentUser(required=false)` 的 uid 与发布人比对得出，未登录为 false |
| 39 | 订阅关键词重复检测**新增唯一索引** `uk_user_type_keyword(user_id,type,keyword)`（V4 迁移） | 原 `uk_user_type_target(user_id,type,target_id)` 只能兜分类订阅（target_id 非空）；关键词订阅 target_id 为 NULL，MySQL 唯一键对 NULL 不冲突，重复订阅无法靠 1062 判重 | 两个唯一索引互补：分类由 `uk_user_type_target` 兜、关键词由 `uk_user_type_keyword` 兜，两类订阅都能「INSERT 捕 1062」幂等，与下单域 `uk_product_active` 同款纪律（先查后插有竞态） |
| 40 | M05 的 `settings` 去掉了契约示例里的 `wxEnabled`（按模板粒度开关） | P23 只有一个总开关，没有模板级 UI，留着 `wxEnabled` 是永远为空的死字段（M08 章节已声明删除，但 M05 示例是旧版未同步） | M05 内嵌 `settings` 与 M08 GET 同构：`{enabled, quietStart, quietEnd, dailyLimit}`，一次 M05 拿全，前端 P23 无需再调 M08 |
| 41 | `targetPath` 由服务端**反查业务对象**拼，失效返回 null | 契约要求「`bizType`+`bizId` 映射，失效目标返回 null」。但订单跳转需要 `orderNo`（业务单号），而 `ct_message.biz_id` 存的是订单主键 id，两者不一致，不能直接拼 | `MessageTargetResolver` 集中映射：ORDER/REFUND/SETTLE 反查 `ct_order` 取 `orderNo`，PRODUCT/WANTED 反查存在性后用 id 拼。查不到返回 null。小程序路径定稿后只改这一处 |
| 42 | AI 内部调用超时 **8s → 15s**（`AI_TIMEOUT_MS` 可配） | 契约写「内部 AI 调用 6.5s + 余量 = 8s」。但 glm-5.3-flash 默认带思考（`reasoning_content`，约 600-1300 token，**不支持 `thinking.type=disabled`**，传了报 400），本地实测 4.6~7.1s、ECS 实测 6.6~9.3s，8s 必超时导致 AI01 永远降级 | 服务端超时默认 15s；**契约的 8s 保留为「用户等待体验」上限**，由小程序侧请求超时控制。`max_tokens` 同步从 500 提到 2000（思考计入配额，500 被思考吃光 content 为空）。降级链路不受影响：超时仍回 200 + RULE 模板 |
| 43 | 管理端 AD14 审核通过语义收窄：**仅「已下架(1) → 在售(0)」** | 本项目发布即上架，没有「待审核」态；AD14 是抽检场景。契约原文「从不需审 → 在售」里「不需审」不是状态机里的码值 | `casProductStatus(id, 1, 0)`；AD17 恢复支持「已下架/违规下架 → 在售」两段 CAS；AD15 驳回对交易中(2)/已售出(3)拒绝（有资金在途，交易结束再处置） |

### 6.2 参数键白名单（`sql/data.sql` 已落 31 条，摘关键 9 条）

`PUT /admin/configs/{key}` 只允许改这些键的**值**（键不存在返回 `9004`）。**后台不能新增键**——加键必须走 `sql/migrate/` 迁移脚本随发版上线，否则会出现"后台建了键、代码不读"的假配置。

| 键 | 类型 | 默认 | 影响 |
| --- | --- | --- | --- |
| `mk.product.daily.limit` | INT | `10` | 单用户每日发布上限 |
| `mk.product.contact.daily.limit` | INT | `200` | 商品联系方式查看全局每日总额（`1005` 依据） |
| `mk.product.contact.per.seller.daily.limit` | INT | `100` | 单卖家每日上限（v1.9 新增，与全局维度双限） |
| `mk.wanted.expire.days` | INT | `15` | 求购有效期 |
| `mk.wanted.contact.daily.limit` | INT | `200` | 求购联系方式查看全局每日总额（`4003` 依据） |
| `mk.wanted.contact.per.publisher.daily.limit` | INT | `100` | 单求购发布者每日上限（v1.9 新增，与全局维度双限） |
| `mk.alert.daily.limit` | INT | `3` | 订阅消息日上限 |
| `mk.ai.enabled` / `mk.ai.daily.limit` | BOOL/INT | `true` / `20` | AI 开关与限额（`6001`/`6002` 依据） |
| `mk.support.phone` / `mk.support.email` | STRING | — | 客服信息，经 `/configs/public` 下发 |
| `mk.school.multi_enabled` | BOOL | `0` | 是否开启多校选择：0=单校默认模式，1=开放选校页（V15，免发版切换） |
| `mk.school.default_name` | STRING | `萍乡学院` | 单校模式默认学校全称（对应 `ct_school.name`，V15） |
| `mk.site.agreement.version` | STRING | `v1.0` | 协议版本；**改它等于让全量用户重新同意**，后台需二次确认弹窗 |
| `mk.site.agreement.url` / `mk.site.privacy.url` | STRING | — | 协议与隐私政策地址，合规文案变更不用发版 |

**v1.2 起没有「最低标价」与费率类配置键，这是故意的**：平台不经手资金，价格由买卖双方线下商定，不存在服务费、结算额、最低可售价等概念。`mk.fee.*` / `mk.order.*` / `mk.refund.*` / `mk.settle.*` 已由 Flyway V9 从 `ct_config` 删除，代码侧同步移除读取逻辑。

### 6.3 缓存键一览

前缀统一 `mk:`（与 Redis db 3 的分配一致，ADR-004），**禁止无前缀键**。

| 键 | 内容 | TTL | 实现状态 |
| --- | --- | --- | --- |
| `mk:pv:{pid}:{uid}` | 详情页 UV 去重 | 30min | ✅ 已实现（未登录不计数，见偏差 18） |
| `mk:{uid}:upload:{yyyyMMdd}` | 上传每日配额（100 张） | 至次日 00:05 | ✅ 已实现 |
| `mk:{uid}:product-publish:{yyyyMMdd}` | 发布每日配额（`mk.product.daily.limit`） | 至次日 00:05 | ✅ 已实现 |
| `mk:{uid}:product-contact:{yyyyMMdd}` | 联系方式查看全局配额（`mk.product.contact.daily.limit`） | 至次日 00:05 | ✅ 已实现 |
| `mk:{uid}:product-contact:seller:{sellerId}:{yyyyMMdd}` | 单卖家查看配额（v1.9） | 至次日 00:05 | ✅ 已实现 |
| `mk:{uid}:wanted-contact:{yyyyMMdd}` | 求购联系方式全局配额（`mk.wanted.contact.daily.limit`） | 至次日 00:05 | ✅ 已实现 |
| `mk:{uid}:wanted-contact:pub:{publisherId}:{yyyyMMdd}` | 单求购发布者查看配额（v1.9） | 至次日 00:05 | ✅ 已实现 |
| `mk:{uid}:login:{yyyyMMdd}` | 登录 IP 频控（60 次/小时） | 至次日 00:05 | ⬜ 待实现（当前按天，不按小时） |
| `mk:token:black:{jti}` | 退出登录黑名单 | = token 剩余有效期 | ✅ 已实现 |
| `mk:schools:list` | 学校分组 | 10min | ⬜ 不实现（偏差 10：走索引 <1ms，加缓存收益为负） |
| `mk:cats:{schoolId}` | 分类 + 在售数 | 5min | ⬜ 不实现（同上） |
| `mk:feed:{schoolId}:{catId}:{sort}` | 首页首屏 | 60s | ⬜ 不实现（v1 不开） |
| `mk:ai:{uid}:{date}` | AI 次数 | 至次日 00:05 | ⬜ 阶段 6 后段 |
| `mk:price:{schoolId}:{catId}` | 价格参考 | 6h | ⬜ 阶段 6 后段 |

**配额键统一格式为 `mk:{uid}:{scene}:{yyyyMMdd}`**，scene 是代码里的常量（`RateLimiter.SCENE_*`），
不允许调用方随意传字符串——散落的字面量会产生互不相干的键，配额被绕过。
`INCR` 与 `EXPIRE` 在同一个 Lua 脚本里完成，避免「自增成功、设过期前进程被杀」留下永不过期的键。

---

## 7. 决策结果（v1.1 · 已由产品确认）

> 初稿 9 项待确认，2026-10-25 全部定稿；其中 1/2/7 三项随交易域下线作废（2026-10-28），编号保留。下表是**最终结论 + 落地位置**，编码按此执行，不要再翻旧默认值。

| # | 议题 | 最终结论 | 落地位置 |
| --- | --- | --- | --- |
| 3 | 手机号 pepper 轮换 | **不轮换**，`MK_PHONE_PEPPER` 写死；更换即全部 `phone_hash` 失效 | `.env`（已生成，不可更换） |
| 4 | 商品联系方式查看限额 | **20 次/日**，并配置化为 `mk.product.contact.daily.limit`（求购侧 10 次/日） | `data.sql` 键 + 频控拦截器 |
| 5 | 提醒总开关存储 | **落库** `ct_user.alert_enabled`（不再用 Redis） | `sql/migrate/20261025_v1.1_*.sql` |
| 6 | 协议同意状态存储 | **落库** `ct_user.agreement_version` + `agreement_time`；版本源 `mk.site.agreement.version` | 同上 + `UserService.acceptAgreement()` |
| 8 | 学籍核验 | **不做**，仅微信手机号 + 学校自选；文案不得出现"已认证学生" | — |
| 9 | 号码隐私（虚拟号） | **不做**，`GET /products/{id}/contact` 与 `POST /wanted/{id}/contact` 直接返回真实号码 | — |

### 7.1 v1.1 变更对编码的强制要求

1. **配置读一次就够**：`ConfigService` 用 `ConcurrentHashMap` 缓存 + `ct_config` 更新后广播失效（单机单体，直接清 Map 即可）。**不要在 10 个 Service 里各写一遍读库**——原项目就是这么散掉的，改配置要重启三个地方。
2. **`Boolean` 类型配置禁止用 `Boolean.parseBoolean()` 解析**：它把 `"1"` 解析成 `false`。本项目布尔配置统一 `"1"/"0"` 或 `"true"/"false"` 双兼容：`"1".equals(v) || "true".equalsIgnoreCase(v)`；`mk.ai.enabled` 是 `BOOL` 且历史值是 `"true"`，两套都要能读。
3. ~~金额裁剪写在 VO 组装层~~（v1.2 无金额字段，条目作废）。
4. **协议版本校验放在登录后第一个业务请求**（用拦截器），不是每个接口都查库：`ct_user.agreement_version` 随 token 缓存在服务端会话上下文（token 里塞 `agv` 声明，改版本时 token 里的旧值天然失效，不需要主动踢人）。

---

## 8. 阶段 6 落地清单

### 8.1 Controller 骨架（C 端 9 个 + 后台 1 组）

| Controller | 路径 | 接口数 | 依赖模块 |
| --- | --- | --- | --- |
| `AuthController` | `/auth` `/user` | 9 | auth, school |
| `SchoolController` | `/schools` | 3 | school |
| `CategoryController` | `/categories` | 1 | catalog |
| `ProductController` | `/products` `/favorites` | 15 | catalog, alert, ai |
| `UploadController` | `/upload` | 1 | common |
| `WantedController` | `/wanted` | 9 | wanted, alert |
| `MessageController` | `/messages` `/subscriptions` | 10 | message, alert |
| `AiController` | `/ai` | 3 | ai |
| `ConfigController` | `/configs` | 1 | common（读 `ct_config`） |
| `admin/*` | `/admin` | 30 | 全部（只读为主） |

### 8.2 编码顺序（按"能跑通的最小闭环"排）

1. **公共层**：✅ `ApiResult`、`ErrorCode`、`BizException`、`GlobalExceptionHandler`、`JwtUtil`、游标编解码 `CursorCodec`、`@CurrentUser` 解析器、`AuthInterceptor` + `@PublicApi`、`TokenBlacklist` —— 这层不稳，后面全是返工。
2. **登录 + 选校 + 分类 + 学校**：✅ 已交付 A01/A03/A04/A05/A07/A09、S01/S03、P01（9 个接口），实测 22 项冒烟全过 → 小程序能进首页。
3. **发布 + 上传 + 列表 + 详情**：✅ 已交付 U01、P02/P03/P04/P05/P06/P07/P08/P09/P10/P11/P12/P13（13 个接口），47 项单测 + **101 项真库冒烟全过** → 有数据可看、可收藏、可分享加权。
4. ~~下单 + 支付 + 回调 + 列表/详情~~（v1.2 交易域整体下线）。
5. ~~凭证 + 确认收货 + 结算 + 收入页~~（v1.2 下线）。
6. ~~退款 + 仲裁~~（v1.2 下线）；新增 **P14 标记已售出**（`POST /products/{id}/sold`）。
7. **求购 + 消息 + 提醒**：✅ 已交付 W01~W09（档 6 完成）+ M01~M09（档 7 完成，共 10 个操作：消息 M01~M04 + 订阅/提醒/额度 M05~M09），106 项单测 + **36 项真库冒烟全过**（含 V4 订阅关键词唯一索引迁移）→ 留存功能闭环。
8. **AI + 后台其余**：✅ 已交付 AI01~AI03 + AD01~AD41（44 个接口，档 8 完成），112 项单测 + **31 项真库冒烟全过**（含真调火山 AI 生成成功、双向越权拦截、登录锁定、费率边界校验）→ **后端 C 端 + 管理端全量收官**。

每完成一档立即联调（小程序 + Postman），**不留"全部写完再联调"**。

### 8.3 技术栈基线（2026-10-25 已实测，非推断）

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| Java | **17**（release=17） | 本机 17.0.19、服务器 17.0.20.1、镜像 `eclipse-temurin:17-jre-jammy` |
| Spring Boot | **3.5.16** | parent；**不升 4.x**（见 ADR-007） |
| mybatis-spring-boot-starter | **3.0.4** | 官方声明支持 Boot 3.2–3.5；4.x 适配未发布 |
| springdoc-openapi-starter-webmvc-ui | **2.8.6** | 仅 `dev` profile 开启 |
| mysql-connector-j | 由 parent 管理 | `runtime` |
| wechatpay-java | **0.2.17** | 纯 Java SDK，无 Spring 依赖，JDK 17 无障碍 |
| 连接池 | **HikariCP** | Spring Boot 默认；**不引 Druid**（`druid-spring-boot-4-starter` 在 Central 不存在，且省 1 份内存） |
| 构建 | Maven 3.9.9 + `<maven.compiler.release>17</maven.compiler.release>` | 不用 `source/target` |

**实测已通过**（最小工程）：`mvn package` 无冲突 → 启动 **1.97 s** → Tomcat 10.1.55 → `jakarta.validation` 生效（非法入参 400）→ records / sealed / 文本块 / `instanceof` 模式匹配全部正常。

**三条编码硬约束**：

1. **全部 `jakarta.*`**。`javax.servlet.*`、`javax.validation.*`、`javax.annotation.*` 一出现，几乎肯定是复制了旧项目代码或 IDE 补错了 import，编译期就会炸。
2. **不能用 `switch` 模式匹配**（`case Ok ok ->` 这种）。它在 JDK 17 **仍是预览特性**，实测编译报"是预览功能，默认情况下禁用"。也不要靠 `--enable-preview` 绕过：class 文件会带预览标记，运行时缺参数就是 `UnsupportedClassVersionError`，且只有部署时才暴露。用 `instanceof` 模式匹配替代。同理 `record patterns`、虚拟线程、字符串模板在 17 都不可用。
3. **healthcheck 用 `/actuator/health/liveness`**，不能用 `/actuator/health`。实测后者在 DB/Redis 不通时返回 **DOWN**，拿它做容器健康检查会导致"依赖抖一下、应用连环重启"。

4. **计数字段用 `int`，只有主键用 `Long`**。`JacksonConfig` 把 `Long` 全局序列化成字符串（BIGINT 主键超 JS 安全整数），如果 `onSaleCount` / `soldCount` / `expiresIn` 也写成 `long`，响应里会变成 `"0"` 字符串，前端 `count > 0` 静默失效。这条在阶段 6 第 2 天实测踩到（`/categories` 的 `onSaleCount` 返回 `"0"`），单测测不出来，只有真接口才暴露。

5. **新增接口默认需要登录**，免鉴权必须显式标 `@PublicApi`。漏标的后果只是"多要求一次登录"，漏掉鉴权的后果是"任何人读别人的订单"，所以是 fail-closed。`@PublicApi` 接口带坏 token 也照常放行（清了本地 token 的用户仍能浏览学校与分类）。

6. **金额一律 `BigDecimal`，全局序列化成 `"45.00"` 字符串**。`JacksonConfig.MoneySerializer` 统一 `setScale(2, HALF_UP).toPlainString()`。这条是契约 §1.6 的硬要求，实测踩到两次：`origPrice` 返回 `89.0`、`priceOnFavorite` 返回 `45.0`——都是 Jackson 默认把 `BigDecimal` 输出成 JSON number。**不要为了省事把金额写成 `double` 或 `String` 字段**：前者算钱有误差，后者会把校验责任推给每个调用方。

7. **状态校验必须在服务端现算，不能信任请求体**。状态变更一律 `WHERE status = ?` 的 CAS，影响 0 行回 `2009`；上下架/标记售出/删除都必须先 `requireOwnProduct` 校验归属。

### 8.4 阶段 6 首日的两件事（工具链已提前验完，不用重做）

1. ~~**JDK 17 编译**~~ → ✅ **2026-10-25 已实测通过**（`mvn package` + 启动 + jakarta 校验 + JDK 17 语法边界），结论见 §8.3。首日不必再重复验证工具链，直接建 `cm-parent` 多模块骨架。

2. ~~`PlatformFeeCalculator` 单测~~（v1.2 已随交易域删除该类）；改为跑 `ProductService` 状态机单测：在售→已售出→重新上架、下架→标记售出、非法状态返回 `2009`。

### 8.5 验收口径（阶段 7 用）

| 类别 | 用例 | 期望 |
| --- | --- | --- |
| 商品状态机 | 在售 → 标记售出 → 重新上架 | `SOLD` 后 `POST on-shelf` 回到 `ON_SALE`，每次 CAS 只推进一次 |
| 状态非法 | 对 `SOLD` 调 `off-shelf` | `2009`，商品状态不变 |
| 联系方式频控 | 同一用户当日第 21 次 `GET /products/{id}/contact` | `1005`，当日计数不越界 |
| 越权 | 非卖家调 `POST /products/{id}/sold` | `1003` |
| 数据边界 | 传 `schoolId` 请求体 | 被忽略，仍按 token 的学校过滤 |
| 降级 | 断开 AI / Redis | 发布仍成功，AI 走模板，限流放行 |
| 提醒开关 | 关开关后触发上新/降价提醒 | 订阅类不推；`ct_user.alert_enabled=0` 落库 |
| 协议升版 | 改 `mk.site.agreement.version` | 老用户下次请求 `1107`/弹协议，重认后落新版本与时间 |

### 8.6 上线前置：v1.2 数据库变更（必须先于代码）

纯信息撮合改造对应 Flyway **`V9__remove_trade_domain.sql`**：回填历史 `status=2` → `1`、清理交易配置键、重写角色权限、删除 7 张交易域表（含 `ct_user_wallet`）。上线顺序固定为：

1. 备份（`mysqldump campus_market`，删表不可逆）。
2. 发代码，由 Flyway 自动执行 V9（幂等，可重复跑，第二次影响 0 行）。
3. 校验：`SHOW TABLES` 应为 18 张，`ct_config` 应为 31 条，`ct_product` 无 `status=2`。

新建库直接跑 `sql/schema.sql` + `sql/data.sql` 即含全部变更（18 表 / 31 键），无需再跑 `sql/migrate/` 历史脚本。

---

**文档结束 · v1.2（2026-10-28 纯信息撮合改造：交易域整体下线，18 表 / 82 个操作）**
