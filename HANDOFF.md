# 项目交接记录（HANDOFF.md）

> 每次新开对话或由其他智能体接手时，先阅读本文件对齐当前运行态、最近改动和待办项。每次完成代码修改、Bug 修复、数据库迁移或服务器发布后，必须在「变更交接日志」顶部追加一条记录，并同步刷新「当前运行态」和「待办与未决项」。严禁写入密码、密钥、Token、AppSecret 等敏感凭证。

## 当前运行态（截至 2026-12-31）

| 项目 | 当前状态 |
| --- | --- |
| 分支与提交 | `main`（已与 `origin/main` 同步；线上提审包 `2.1.1` 为 `512c446` 方案 A；当前本地最新为方案 B「商品交易咨询」预览版） |
| 业务模式 | 纯信息撮合 v2.0（已移除在线交易、订单、退款、结算域），极简 AI 发布 V1 |
| 学校模式 | **单校默认模式**（`mk.school.multi_enabled=0`，`mk.school.default_name=萍乡学院`，线上 `id=688`）。后台把 `mk.school.multi_enabled` 改为 `1` 即可免发版恢复选校页 |
| 登录与手机号 | **新老用户 1 次点击微信一键登录**（未勾协议弹确认框「同意并登录」直通，取消登录页强制第二步绑手机号）。手机号门槛仅保留在发布闲置/求购提交时（`?mode=phone`，暂不绑定不清空登录态） |
| 小程序皮肤 | 营地篝火（`campfire`）17/17 页全覆盖，4 项自定义底栏；`miniprogram/assets/campfire/` 全部 12 张运行图（含新增 `empty-search.png`）均为压缩 `.png` 并加入 `packOptions.include` |
| 生产服务器 | SSH 别名 `campus-market`（`root@101.37.78.97`，专用密钥 `~/.ssh/campus_market_ed25519`），部署目录 `/opt/campus-market` |
| 线上服务状态 | `mk-backend`、`mk-mysql`、`mk-redis` 均运行且健康，宿主 `nginx` 为 `active`；对外接口 `https://hyfastservice.com/mk/api`；生产 `AI_MODEL` 已切换为 `doubao-seed-2.0-mini`；萍乡学院（`id=688`）冷启动种子已灌入，已按审核合规清理 3 条交友/捞人历史假数据 |
| 数据库迁移 | Flyway 已执行至 **`V15`**（`V14` 放宽售价 `>=0` 与预算可空；`V15` 单校默认模式配置），`ct_config` 共 37 个键 |
| 线上运行包 | 已部署 commit `376f8c0`（`/opt/campus-market/jar/campus-market.jar`，旧包已备份） |

### 生产发布注意事项（实踩坑位）

- 服务器为 `docker-compose 1.29.2`（带横杠）搭配 Docker 29，执行 `docker-compose up -d --force-recreate` 会报 `KeyError: 'ContainerConfig'`。
- 标准发版步骤：
  1. 本地 JDK 17 打包：`JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home mvn -f server/pom.xml -DskipTests clean package`
  2. 备份旧包并上传新包至 `/opt/campus-market/jar/campus-market.jar.new`
  3. 原子替换后先删除旧 `mk-backend` 容器（数据全在宿主机 bind mount），再重建：
     `cd /opt/campus-market && mv jar/campus-market.jar.new jar/campus-market.jar && docker rm -f mk-backend && docker-compose up -d --no-deps backend`
  4. 验收：`https://hyfastservice.com/mk/api/health`、`configs/public`、`products?guestSchoolId=688` 以及 `mk_schema_history`。

### 常用本地验证命令

- 后端测试（本机默认 JDK 23 限制 Mockito self-attach，请切 JDK 17 + byte-buddy agent）：
  `JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home mvn -f server/pom.xml test -DargLine="-javaagent:$HOME/.m2/repository/net/bytebuddy/byte-buddy-agent/1.17.8/byte-buddy-agent-1.17.8.jar"`
- 后端编译（仓库提交门禁）：
  `JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home mvn -f server/pom.xml -DskipTests compile`
- 小程序回归、皮肤与跨引用检查（从仓库根目录执行）：
  `node tools/check-miniapp-skin.js --theme campfire --complete && node tools/check-wxml-fields.js && (cd miniprogram && node tools/check-cross-refs.js && for f in tools/test-*.js; do node "$f" || exit 1; done)`

## 待办与未决项

- [ ] **真机体验版验收**：小程序版本 **`2.1.0`**（commit `70aff5b`，762.1 KB）已上传至微信公众平台；模拟器 `remote=1` 已确认可正常看到线上服务端数据。请在后台选为体验版并在真机关闭调试模式复测：冷启动直进萍乡学院、1 次点击微信登录、发布面议（0 元）、找同学点相关闲置跳转无乱码、私信发单字符 `?`、搜索/选校无结果「找不到」插画、iOS 底栏图标与 Logo 显示。
- [ ] **修复 `selfcheck.py` 模板字面量误报**：`miniprogram/tools/selfcheck.py` 对 `pages/search/index${query}` 报未注册跳转目标（非代码 Bug，待放宽静态校验正则）。
- [ ] **提审前替换订阅模板 ID**：将 `miniprogram/utils/config.js` 的 `SUBSCRIBE_TMPL_PRICE_DROP` 替换为正式模板 ID。
- [ ] **生产联系方式密钥独立配置**：生产启动日志提示未显式配置 `cm.crypto.contact-key`（目前由 JWT 密钥派生）；后续更换 JWT 密钥前建议在 `.env` 显式配置独立 `MK_CONTACT_KEY`。

## 变更交接日志（按时间倒序）

### 2027-01-02 · 本次提交 · 商品详情页改版为「方案 B：去聊天化商品交易咨询」（待预览）

- **改动**：按用户要求开发测试版，保留「收藏 / 查看联系方式 / 咨询此商品」三按钮（卖家视角为「管理我的商品 / 商品咨询」）；弹窗彻底去 IM 化：顶部显示商品缩略图/标题/价格与「仅用于沟通成色、议价与校内交接」，去掉对方昵称/头像与左右聊天气泡，改为全宽卡片式问答记录（`我的提问` / `买家咨询` / `卖家回复` / `我的回复`），移除 3 秒实时轮询（改为打开加载 + 提交刷新 + 手动「刷新」），新增 4 个交易快捷提问胶囊（`还在吗？` / `哪里方便面交？` / `可以小刀吗？` / `什么时候方便取？`）与表单式「提交咨询 / 提交回复」按钮。
- **验证**：`node --check`、IM 敏感词自查（界面文案归零）、`check-miniapp-skin.js --theme campfire --complete`（17/17）、`check-wxml-fields.js`、`check-cross-refs.js`（0 错误）及 7 套 `test-*.js`（94 项断言）全部通过。
- **关键文件**：`miniprogram/pages/product-detail/index.wxml`、`miniprogram/pages/product-detail/index.js`、`miniprogram/pages/product-detail/index.wxss`、`miniprogram/tools/test-ux-fixes.js`、`HANDOFF.md`、`Task.md`。
- **线上状态**：尚未上传新体验版（微信公众平台仍为 `2.1.1` 方案 A），待用户在微信开发者工具预览确认效果后再决定是否上传 `2.1.2` 提审。

### 2026-12-31 · `512c446` · 微信审核合规加固（方案 A）：下线私信 UI 并清理 3 条交友/捞人假数据

- **驳回原因**：微信审核报《常见拒绝情形 2.1》——商品详情页「私信发布者」弹出 1 对 1 实时聊天窗，被判定涉及陌生人/熟人即时沟通，要求补 `社交-陌生人交友` 类目。
- **前端改造**：`pages/product-detail/index.wxml` 移除「私信发布者 / 买家留言」按钮、半屏聊天弹层及对应登录弹窗文案，买家仅保留「查看联系方式」主按钮；`pages/product-detail/index.js` 新增 `PRIVATE_MSG_ENABLED = false` 开关（停用未读拉取、轮询与跳转自动弹层，后端接口保持兼容未删）；同步清理 `request.js` 注释中的「私信」。
- **数据清理（严格先改表再删库）**：先在 `sql/mock-data-registry.md` 标记 `pending_delete`，再事务删除 `mock_px` 下商品 `88506`（含图 `78`，「帮美女室友找对象」）及需求 `102`（「给闺蜜找对象 性格超好」）、`103`（「捞人 昨天图书馆三楼白T男生」），回填状态为 `deleted`；同步将 `coldstart_px` 中 6 条描述的「私信」替换为「联系我 / 查看联系方式」（并更新 `sql/seed_pingxiang_coldstart_20261231.sql`）。线上复查含「找对象/捞人/交友/脱单/约会/私信/聊骚」记录归零。
- **验证**：`node --check`、`check-miniapp-skin.js --theme campfire --complete`（17/17）、`check-wxml-fields.js`、`check-cross-refs.js`（0 错误）及 7 套 `test-*.js`（94 项断言）全部通过。
- **关键文件**：`miniprogram/pages/product-detail/index.wxml`、`miniprogram/pages/product-detail/index.js`、`miniprogram/utils/request.js`、`miniprogram/tools/test-ux-fixes.js`、`sql/mock-data-registry.md`、`sql/seed_pingxiang_coldstart_20261231.sql`、`HANDOFF.md`、`Task.md`。
- **线上状态**：数据库清理与文案更新已生效；小程序代码待上传 `2.1.1` 重提审核。

### 2026-12-31 · `1b28225` · 建立假数据总登记表并固化先表后库规则

- **内容**：全量盘点线上数据库假数据并登记至 [sql/mock-data-registry.md](sql/mock-data-registry.md)（共 3 批：`coldstart_px`、`mock_px`、`mock_openid`；合计 **25 位假用户、63 件假商品/服务、29 条假需求**），附按批次事务删除 SQL 与新增登记流程；在 `AGENTS.md` 新增强制规则：后续增删改假数据必须先改登记表再操作数据库。
- **关键文件**：`sql/mock-data-registry.md`、`AGENTS.md`、`HANDOFF.md`。
- **线上状态**：仅文档与规范变更（只读核对数据库，未做写操作）。

### 2026-12-31 · `e57dddf` · 修复需求详情页发布者头像未走 `imgUrl` 导致加载失败

- **问题现象**：查看「找同学」详情页时，报错 `/Desktop/campus-market/miniprogram/mk/upload/seed/coldstart/avatar-06.jpg` 无法加载。
- **根因**：线上 `/mk/upload/seed/coldstart/avatar-06.jpg` 实际已存在（`HTTP 200 image/jpeg`）；但 `miniprogram/pages/wanted-detail/index.js` 未将 `w.publisher.avatar` 经过 `imgUrl()` 补全域名，导致模拟器把相对路径当成本地包内路径。全站 `<image src=>` 排查确认其余动态图片（含 `product-detail` 的 `sellerAvatar` / `peerAvatar` / `images`）均已正确调用 `imgUrl()`。
- **修复与验证**：`wanted-detail/index.js` 对 `publisher.avatar` 调用 `imgUrl()`；`test-ux-fixes.js` 新增对应回归用例（17/17 通过），`check-miniapp-skin.js --theme campfire --complete`、`check-cross-refs.js` 通过。
- **线上状态**：源码已修复推送；小程序体验版 `2.1.0` 待重新上传新版以包含本修复。

### 2026-12-31 · `b1545c4` · 萍乡学院冷启动数据与 46 张实拍风图片上线

- **图片压缩与上传**：将用户提供的 `/Users/liuxiangmiao/Desktop/image` 共 46 张图片（36 张 `1152×864` 商品/服务图 + 10 张 `1024×1024` 头像）压缩为 `960×720`（Q82）/ `320×320`（Q85）渐进式 JPG，总计 **`30.37 MB → 4.16 MB`**，上传至服务器 `/opt/campus-market/data/upload/seed/coldstart/`（对外 `/mk/upload/seed/coldstart/*.jpg`）。
- **幂等灌库**：新增 [seed_pingxiang_coldstart_20261231.sql](sql/seed_pingxiang_coldstart_20261231.sql)（含一键清理 SQL，种子账号以 `openid LIKE 'coldstart_px_%'` 标记，不含真实手机/微信/QQ）；线上执行新增 **10 位种子同学 + 36 件商品/服务 + 36 条图片记录 + 14 条「找同学」需求**（含面议 `price=0.00` 及 `budget_max=NULL` 预算面议样本，发布时间自然错开近 6 天）。
- **线上验收**：全校在售规模达 **57 件**（服务 8 / 跑腿 4 / 数码 8 / 图书 7 / 生活 9 / 美妆 6 / 宿舍好物 8 / 其他 7），有效需求 **14 条**；抽检 `products`、`products/88541`、`wanted`、`categoryId=10` 均正常返回，**46/46 张公网 HTTPS 图片 HEAD 校验均为 `200 image/jpeg`**。
- **关键文件**：`sql/seed_pingxiang_coldstart_20261231.sql`、`HANDOFF.md`、`Task.md`。
- **线上状态**：已生效。

### 2026-12-31 · `9ff0651` · 模拟器支持 `remote=1` 直连线上服务器后端（已验证可见数据）

- **问题原因**：`miniprogram/utils/config.js` 在开发者工具模拟器（`develop`）默认请求本地网关 `http://127.0.0.1:18082/mk/api`；本地库停在旧结构（`configCount=35`，萍乡学院 `688` 下 0 件商品），导致模拟器看不到线上数据。
- **改动**：`config.js` 新增 `REMOTE_ORIGIN`；`app.js` 与 `request.js` 新增仅限模拟器的 `remoteMode`（`?remote=1`），并在 `local`/`remote` 环境切换时自动清理 `mk_token`/`mk_logged_explicit`/`mk_phone_checked`/`mk_public_config`/`mk_school` 防串环境 401；`project.private.config.json` 恢复编译模式「小短弓 · 线上服务器（真实数据）」「小短弓 · 线上服务器（登录页）」「小短弓 · 演示首页」。
- **验证**：`check-miniapp-skin.js --theme campfire --complete`（17/17）、`check-wxml-fields.js`、`check-cross-refs.js`（0 错误）及 7 套 `test-*.js`（含新增 `remote=1` 与切环境清缓存用例，共 93 项）全过。用户已在微信开发者工具确认可正常看到服务端数据。
- **线上状态**：仅影响模拟器开发联调；真机与体验/正式版行为不变。线上核验：`products?guestSchoolId=688` 返回 20 件真实商品，`wanted?guestSchoolId=688` 当前为 0 条。

### 2026-12-31 · `70aff5b`（及本次文档更新） · 生产 `AI_MODEL` 切换、补齐「找不到」插画并上传小程序 `2.1.0`

- **生产 AI 模型切换**：在 `campus-market` 实测 `doubao-seed-2-1-lite-260915` 耗时 `1.05s`、`doubao-seed-2.0-mini` 耗时 `0.44s`（均 HTTP 200）；备份 `/opt/campus-market/.env` 后将 `AI_MODEL` 切换为 `doubao-seed-2.0-mini` 并以 `docker rm -f mk-backend && docker-compose up -d --no-deps backend` 重建容器，容器 `healthy`（启动 `9.68s`），`printenv AI_MODEL` 确认生效，`/mk/api/health` 与 `/mk/api/configs/public` 正常。
- **营地篝火「找不到」插画**：生成透明底 RGBA 母图 `design/xiaoduangong/themes/campfire-art/empty-search.png`（`1152×864`，1.67 MB）与压缩透明索引色运行图 `miniprogram/assets/campfire/empty-search.png`（`342×257`，13.5 KB），接入 `pages/search/index.wxml` 与 `pages/school-select/index.wxml`（补 `.empty-illustration` 样式），同步更新 `skin-manifest.json` 与 `image-prompts.txt`。
- **验证与上传**：`check-miniapp-skin.js --theme campfire --complete`（17/17）、`check-wxml-fields.js`（7 页）、`check-cross-refs.js`（0 错误）及全部 7 套 `miniprogram/tools/test-*.js`（92 项断言）通过；注：`selfcheck.py` 存在既有模板字面量误报 `pages/search/index${query}`。已通过微信开发者工具 CLI 上传小程序版本 **`2.1.0`**（AppID `wx58e0b2c3308470af`，包体积 `762.1 KB`）。
- **关键文件**：`design/xiaoduangong/themes/campfire-art/empty-search.png`、`miniprogram/assets/campfire/empty-search.png`、`design/xiaoduangong/themes/skin-manifest.json`、`miniprogram/pages/search/index.wxml`、`miniprogram/pages/school-select/`、`HANDOFF.md`、`Task.md`。
- **线上状态**：后端 `AI_MODEL=doubao-seed-2.0-mini` 已生效；小程序 `2.1.0` 已上传待设体验版并真机复测。

### 2026-12-31 · 本次提交 · 在 AGENTS.md 补充 Notion MCP 资料查询指引

- **内容**：在 `AGENTS.md` 新增「凭证与服务器资料（Notion）」章节，说明开发相关凭证与服务器信息存放在仓库所有者的 Notion 中（`账号与服务配置 / 小短工`），需要时可在本机通过 Notion MCP 查询，并重申严禁将敏感凭证写入仓库或回复。
- **关键文件**：`AGENTS.md`、`HANDOFF.md`。
- **验证**：已核对 `git diff`。
- **线上状态**：仅文档变更。

### 2026-12-31 · `0476ee0` · 生产后端发布与 SSH 免密配置

- **内容**：生成 `~/.ssh/campus_market_ed25519` 并配置 `root@101.37.78.97` 免密公钥与 `~/.ssh/config` 别名 `campus-market`；打包并部署 commit `376f8c0` 至 `/opt/campus-market/jar/campus-market.jar`；备份旧包，用 `docker rm` + `docker-compose up -d --no-deps backend` 绕开 `ContainerConfig` 兼容报错。
- **验证**：Flyway 自动从 `V13` 迁至 `V15`（`V14`、`V15` 均 `success=1`）；`ct_config` 自检 37 键；实测线上 `health`、`configs/public`（`multiSchoolEnabled=false`、`defaultSchool={id:688,name:"萍乡学院"}`）、`products?guestSchoolId=688` 全返回 200 且 `code=0`。
- **关键文件**：`Task.md`。
- **线上状态**：后端已上线生效。

### 2026-12-31 · `376f8c0` · 单校默认萍乡学院、1 次点击登录及修复学生反馈 3 个 Bug

- **单校默认模式**：新增 Flyway `V15__single_school_default.sql`（同步 `sql/data.sql`）写入 `mk.school.multi_enabled=0`、`mk.school.default_name=萍乡学院`；`SchoolMapper`/`SchoolService` 新增按校名查启用学校；`GET /configs/public` 新增 `multiSchoolEnabled` 与 `defaultSchool`；`UserService.login` 自动绑定或将旧账号统一切回默认学校；小程序 `app.ensurePublicConfig()` 自动对齐学校（游客直写本地，已登录自动 `PUT /user/school` 换签 token），首页/我的/设置收起切校入口，保留 `pages/school-select/index` 供后台免发版恢复。
- **1 次点击微信登录**：移除登录页强制第二步绑手机号；未勾协议点登录时弹确认框「同意并登录」直通；`request.requireLogin(afterLogin, { requirePhone })` 默认不拦手机号，仅发布闲置/求购提交时传 `requirePhone: true` 进 `?mode=phone`，暂不绑定不清空登录态。
- **修复学生反馈的 3 个 Bug**：
  1. 找同学点相关闲置后搜索框填入 `%E6%95%B0%E7%A0%81` 且 0 结果：根因为 `wanted-detail/index.js` 同时传了 `kw` 和 `categoryId`，`search/index.js` 未解码。修复为有 `categoryId` 时只传 `browse=1&categoryId=...`，并在 `search`、`publish-wanted`、`school-select` 补安全 `decodeURIComponent`。
  2. 发布点面议提示「售价不能为 0」：确认本地 `c25b36a` 与 `V14` 已放宽允许 `0`，根因为线上此前停在 `V13` 旧包；统一前端 `body.price` 为字符串 `'0'`，补 `ProductNegotiablePriceTest`。
  3. 私信发单字符 `?` 报「参数有误，请检查后重试」：根因为 `MessageRequest` 与 `ProductMessageService` 要求最短 2 字，且 `request.js` 未解析 `GlobalExceptionHandler` 平铺 `1001` `data` 字段错误。修复为放宽至 `1-200` 字并修复 `handleBody` 错误提取。
- **验证**：后端 `mvn test` 143/143、`mvn -DskipTests compile` 通过；小程序 11 个改动 JS `node --check` 通过；7 套回归测试全过；皮肤校验 17/17；跨引用检查 0 错误。
- **关键文件**：`V15__single_school_default.sql`、`UserService.java`、`ConfigController.java`、`PublicConfigVO.java`、`SchoolMapper.java`、`SchoolService.java`、`ProductMessageController.java`、`ProductMessageService.java`、`miniprogram/app.js`、`miniprogram/utils/request.js`、`miniprogram/pages/login/`、`miniprogram/pages/home/`、`miniprogram/pages/profile/`、`miniprogram/pages/settings/`、`miniprogram/pages/wanted-detail/`、`miniprogram/pages/search/`、`document/api/openapi.yaml`、`document/api/06_接口设计说明书_campus-market_v1.0.md`、`Frontend.md`、`Task.md`。
- **线上状态**：后端已随 `0476ee0` 部署；小程序端待上传体验版。

### 2026-12-31 · `39c2b00` · 重写 README 文档

- **内容**：同步纯信息撮合 v2.0、营地篝火 17 页皮肤、极简发布 V1、iOS PNG 运行图修复及本地演示/全栈启动与质量门禁命令。
- **关键文件**：`README.md`。
- **线上状态**：仅文档变更。

### 2026-12-31 · `3015abc` · 修复 iOS 真机营地篝火图标与 Logo 空白

- **内容**：将 `miniprogram/assets/campfire/` 全部 11 张运行图由 `.webp` 转为保留透明通道的压缩 `.png`（131.3 KB → 126.0 KB）；同步更新 15 个 WXML、`custom-tab-bar/index.js`、`skin-manifest.json`；在 `miniprogram/project.config.json` 的 `packOptions.include` 显式纳入 `assets/campfire` 防止误裁剪；在 `tools/check-miniapp-skin.js` 禁用主题运行图 `.webp`。
- **线上状态**：小程序端待随新版体验版一起上传验证。

### 2026-12-31 · `5a83028` · 出闲置 AI 识图非商品容错

- **内容**：`/ai/publish-suggest` 新增 `recognized` 字段与 `isItem` 判定；非商品图（截图/文档等）、读图失败或 AI 不可用时一律返回 `recognized=false`，不再回填通用模板；小程序展示「无法识别」横幅与提示，清掉此前 AI 预填内容并保留用户手填。
- **验证**：`AiRulesTest` 10 项、`test-ux-fixes.js` 11 项通过，真实模型实测截图 `isItem=false`、实拍商品 `isItem=true`。
- **关键文件**：`AiService.java`、`AiVO.java`、`miniprogram/pages/publish/`、`document/api/`。
- **线上状态**：后端已随 `0476ee0` 部署；小程序端待上传体验版。

### 2026-12-31 · `c25b36a` · 极简发布 V1 重构与 `doubao-seed-2.0-mini` 升级

- **内容**：新增 Flyway `V14__relax_publish_price_budget.sql` 放宽售价 `>=0`（`0`=面议）与求购预算可空；升级 `POST /ai/publish-suggest` 输出结构化分类/成色/参考价/风控；新增 `POST /ai/wanted-parse` 解析一句话需求；默认模型切换为 `doubao-seed-2.0-mini`（关思考多模态）；重构出闲置与找物品/找人帮忙页面，全站适配「面议」展示。
- **关键文件**：`V14__relax_publish_price_budget.sql`、`server/.../module/ai/`、`miniprogram/pages/publish/`、`miniprogram/pages/publish-wanted/`。
- **线上状态**：后端与 `V14` 已随 `0476ee0` 部署（待确认生产 `.env` 的 `AI_MODEL` 是否切换）；小程序端待上传体验版。

### 2026-12-31 · `d20838d` · 营地篝火 17/17 视觉收口与浏览转化体验修复

- **内容**：补齐剩余 8 页主题接入，统一暖棕底色 `#FFF7E9` 与 4 项自定义底栏（「通知」升级为标准二级页）；修复闲置详情静默刷新、卖家展示、底栏层级、搜索双返回键与分类筛选、提醒设置游客返回死循环等体验问题，新增 `miniprogram/tools/test-ux-fixes.js`。
- **线上状态**：小程序端待上传体验版。

### 2026-12-30 · `9a0d266` · 安全与提审合规加固

- **内容**：补齐管理员自助改密与超管重置密码、管理端独立 24h JWT、`X-Real-IP` 审计、`WxApiClient` Redis 读降级、`ContentGuard` 去违禁词回显；新增静态法务页 `deploy/legal/`；修复小程序举报入口、协议隐私区分、选校客服按钮与登录半态。
- **线上状态**：后端已上线。

### 2026-12-30 · `c0d46f4` · 纯信息撮合 v2.0 主线合流

- **内容**：合并纯信息撮合主线（Flyway `V9–V13`，移除订单/支付/退款/结算域）、17 页小程序、品牌分享卡、资料中心联系方式自动带入、恢复 `UploadController`，并保留小短弓营地篝火皮肤与本地演示服务/Docker Compose。
- **线上状态**：后端已上线。
