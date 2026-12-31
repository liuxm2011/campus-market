# 小短弓 · 校园集市（campus-market）

面向高校的同校闲置物品与校园技能互助信息撮合微信小程序（纯信息撮合 v2.0 + 极简 AI 发布 V1）。核心闭环为选择学校、浏览或搜索本校闲置与同学需求（找物品 / 找技能）、通过站内私密留言或联系方式线下自行协商交易。

项目配套 AI 识图与一句话结构化发布、营地篝火全站 17 页主题、精准订阅提醒、品牌分享卡片及运营管理后台。

## 近期版本更新

| 日期 | 提交 | 更新内容 |
| --- | --- | --- |
| 2026-12-31 | `9ff0651` | **模拟器 `remote=1` 直连线上服务器后端**：新增仅限模拟器的 `remoteMode` 与 `project.private.config.json` 编译模式「小短弓 · 线上服务器（真实数据）」，切环境自动清理鉴权与学校缓存防串环境 `401`；已确认开发者工具可正常展示线上数据。 |
| 2026-12-31 | `70aff5b` | **生产 `AI_MODEL` 切换、「找不到」插画与 `2.1.0` 上传**：生产切换 `AI_MODEL=doubao-seed-2.0-mini`（实测 `0.44s`）并重建 `mk-backend`；生成并接入透明底营地篝火「找不到」插画 `empty-search.png` 至搜索页与选校页（运行图共 12 张）；CLI 上传小程序 `2.1.0`（`762.1 KB`）。 |
| 2026-12-31 | `376f8c0` | **单校默认萍乡学院、1 次点击登录与 3 个 Bug 修复**：新增 Flyway `V15`（`mk.school.multi_enabled=0`、`default_name=萍乡学院`），`GET /configs/public` 下发单校配置；登录页改为 1 次点击微信一键登录，手机号门槛延后至发布提交；修复相关闲置跳转 URL 解码、面议 `0` 元与私信单字符 `?`（后端已随 `0476ee0` 部署）。 |
| 2026-12-31 | `3015abc` | **iOS 真机主题图修复**：将 `miniprogram/assets/campfire/` 全部 11 张运行图由 `.webp` 转为保留透明通道的压缩 `.png`（共 126.0 KB），纳入 `miniprogram/project.config.json` 的 `packOptions.include` 打包白名单，并在 `tools/check-miniapp-skin.js` 禁止主题运行图使用 `.webp`，解决 iOS 真机底栏图标与 Logo 空白问题。 |
| 2026-12-31 | `5a83028` | **出闲置 AI 识图非商品容错**：`POST /ai/publish-suggest` 新增 `recognized` 字段与 `isItem` 判定；上传屏幕截图、聊天记录、文档等非商品图，以及读图失败或 AI 不可用时，不再预填通用模板，改为提示用户手动填写并保留已有手填内容，不阻断发布。 |
| 2026-12-31 | `c25b36a` | **极简发布 V1 与 `doubao-seed-2.0-mini` 升级**：切换火山引擎 Coding Plan 默认模型为 `doubao-seed-2.0-mini`（关闭思考，实测纯文本约 `0.84s`、带图约 `1.58s`）；新增 Flyway `V14` 放宽售价 `>= 0`（`0` 表示面议）与求购预算上限可空（预算面议）；升级 `POST /ai/publish-suggest` 输出结构化分类、成色、参考价与风控级；新增 `POST /ai/wanted-parse` 解析一句话需求；重构小程序「出闲置」（照片置顶、首图自动识别、面议与折叠次要项）和「找物品 / 找人帮忙」（场景胶囊、一句话输入、AI 智能整理与折叠细节），全站适配面议展示。 |
| 2026-12-31 | `d20838d` | **营地篝火 17/17 皮肤收口与体验修复**：补齐剩余 8 个页面接入，统一全局暖棕底色 `#FFF7E9` 与 4 项自定义底栏（「通知」从隐藏 tab 升级为标准二级页）；修复闲置详情静默刷新、发布者展示、搜索双返回键与分类筛选、提醒设置游客返回死循环及选校/登录/我的发布/设置/首页交互，并新增 `miniprogram/tools/test-ux-fixes.js`。 |
| 2026-12-30 | `9a0d266` | **安全与提审合规加固**：补齐管理员自助改密与超管重置密码、管理端独立 24h JWT、`X-Real-IP` 审计、`WxApiClient` Redis 读降级、`ContentGuard` 去违禁词回显、静态法务页（`deploy/legal/`）及小程序举报入口、协议隐私区分、选校客服按钮与登录半态修复。 |
| 2026-12-30 | `c0d46f4` | **纯信息撮合 v2.0 合流**：合入纯撮合主线（Flyway `V9–V13`，移除交易/订单/退款/结算域）、17 页小程序、品牌分享卡、资料中心联系方式自动带入、恢复 `UploadController`、小短弓皮肤及本地演示服务/Docker Compose。 |

## 核心功能概览

| 端 / 模块 | 主要能力 |
| --- | --- |
| 小程序 C 端 | 17 个页面、4 项自定义底栏（逛校园 / 找同学 / 发布 / 我的）、营地篝火主题；支持选校、浏览搜索、闲置详情与站内留言、找物品与找技能需求、收藏与降价提醒、通知中心与我的发布管理。 |
| AI 发布助手 | 图生闲置结构化建议（`POST /ai/publish-suggest`）、一句话需求解析（`POST /ai/wanted-parse`）、额度查询（`GET /ai/quota`）；支持风控拦截、非商品图判定与失败不阻断降级。 |
| 运营管理端 | 基于 Vue 3 与 Element Plus，涵盖登录、数据看板、学校管理、分类管理、商品审核、求购管理、参数配置、操作日志、管理员管理与角色权限。 |
| 演示与校验工具 | 内置本地内存演示服务 `tools/xiaoduangong-demo/server.mjs`，以及皮肤清单、WXML 字段契约、跨文件引用和结构自检脚本。 |

## 技术栈

| 层 | 选型 |
| --- | --- |
| 小程序 | 微信原生框架（WXML / WXSS / JS），17 页，4 项自定义底栏，营地篝火皮肤（压缩 PNG 运行图） |
| 后端 | Java 17、Spring Boot 3.5.16、MyBatis 3.0.4、HikariCP、MySQL 8、Redis、Flyway（`V1–V15`），模块化单体（`cm-common` + `cm-app`） |
| AI 模型 | 火山引擎 Coding Plan（`/api/coding/v3`），默认 `doubao-seed-2.0-mini`（`thinking.type=disabled`） |
| 管理端 | Vue 3、Vite、Element Plus、Vue Router 4、ECharts（部署前缀 `/mk/admin/`） |
| 部署 | Docker Compose + 宿主 Nginx（`/mk/api/`、`/mk/upload/`、`/mk/admin/`、`/mk/agreement.html`、`/mk/privacy.html`） |

## 目录结构

```text
campus-market/
├── miniprogram/     # 微信原生小程序（17 页、自定义底栏、营地篝火皮肤、自检与单测）
├── server/          # Java 后端（cm-common + cm-app）
│   ├── cm-common/   #   共享内核：Result / ErrorCode / MoneyUtil（无 Web 依赖）
│   └── cm-app/      #   业务模块：system / market / wanted / message / subscription / ai / admin
├── admin/           # Vue 3 运营管理后台（base=/mk/admin/）
├── sql/             # schema.sql、data.sql、增量与验证脚本
├── deploy/          # Docker Compose（生产与本地）、.env.example、Nginx 配置、法务静态页
├── tools/           # 本地演示服务（xiaoduangong-demo）与皮肤/字段契约检查脚本
├── design/          # 原型稿与皮肤资产清单（themes/skin-manifest.json）
└── document/        # 产品、设计、架构、数据库、接口与运维文档
```

## 快速开始

### 方式 A：纯前端演示预览

在仓库根目录启动本地内存演示服务（仅监听 `127.0.0.1:18083`，重启恢复初始数据）：

```bash
node tools/xiaoduangong-demo/server.mjs
```

在微信开发者工具导入 `miniprogram/`，于编译模式下拉菜单选择「小短弓 · 演示首页」或「小短弓 · 演示游客」即可预览全部页面。

### 方式 B：本地全栈联调（Docker Compose）

准备 JDK 17、Maven 和 Docker，在仓库根目录执行：

```bash
mvn -f server/pom.xml -DskipTests package
if [ ! -f deploy/.env.local ]; then
  (umask 077; printf 'LOCAL_JWT_SECRET=%s\n' "$(openssl rand -base64 48)" > deploy/.env.local)
fi
docker compose --env-file deploy/.env.local -f deploy/docker-compose.local.yml up -d
curl --noproxy '*' -fsS http://127.0.0.1:18082/mk/api/health
```

- 在微信开发者工具导入 `miniprogram/` 并使用「普通编译」，开发版模拟器默认请求 `http://127.0.0.1:18082/mk/api`。
- 启用真实 AI 识图与解析时，在未入库的 `deploy/.env.local` 中配置以下变量后重建后端容器：

```env
AI_BASE_URL=https://ark.cn-beijing.volces.com/api/coding/v3
AI_MODEL=doubao-seed-2.0-mini
AI_API_KEY=<火山引擎 Coding Plan API Key>
```

### 方式 C：管理端本地开发

```bash
cd admin
npm install
npm run dev
```

## 测试与质量门禁

后端编译与单元测试（JDK 17，当前共 139 项：`cm-common` 5 项、`cm-app` 134 项）：

```bash
cd server
mvn -DskipTests compile
mvn test
```

小程序皮肤、字段契约、结构自检与 7 个测试套件（在仓库根目录执行）：

```bash
node tools/check-miniapp-skin.js --theme campfire --complete
node tools/check-wxml-fields.js
(cd miniprogram && node tools/check-cross-refs.js && python3 tools/selfcheck.py && for f in tools/test-*.js; do node "$f" || exit 1; done)
```

上述检查覆盖 17/17 主题完整性（含禁用主题运行图 `.webp`）、7 页 WXML 字段白名单、跨文件引用、结构与 JS 语法自检以及全部 7 个小程序测试套件。

## 上线与提审检查清单

- **微信公众平台域名与隐私**：`request` 与 `uploadFile` 合法域名均需配置线上 HTTPS 域名；用户隐私保护指引需声明相册、摄像头、手机号等采集项并审核通过；体验版必须在关闭调试模式下用真机复测拍照上传、识图与发布。
- **订阅消息模板 ID**：将 `miniprogram/utils/config.js` 中的 `SUBSCRIBE_TMPL_PRICE_DROP` 替换为正式模板 ID。
- **生产环境变量**：参照 `deploy/.env.example` 配置数据库、Redis、JWT、加密密钥、微信与火山引擎 `AI_API_KEY`，严禁将真实密钥写入仓库；首次登录管理端后务必立即修改初始密码。
- **数据库增量迁移**：发布新版后端时由 Flyway 自动执行增量迁移至 `V14`（放宽售价与求购预算约束，不删表）。

## 文档导航

| 文档 | 说明 |
| --- | --- |
| [Task.md](Task.md) | 近期版本任务进度与修复记录 |
| [Frontend.md](Frontend.md) | 小程序端登录态、视觉规范与功能演进记录 |
| [miniprogram/README.md](miniprogram/README.md) | 小程序本地启动、演示模式、皮肤管理与合规规则 |
| [server/README.md](server/README.md) | 后端模块划分、路径约定、Flyway 迁移与运维命令 |
| [design/xiaoduangong/themes/campfire-ui-plan.md](design/xiaoduangong/themes/campfire-ui-plan.md) | 营地篝火主题视觉与素材方案 |
| [design/xiaoduangong/themes/skin-manifest.json](design/xiaoduangong/themes/skin-manifest.json) | 皮肤、底栏与页面资源清单 |
| [document/api/06_接口设计说明书_campus-market_v1.0.md](document/api/06_接口设计说明书_campus-market_v1.0.md) | 接口契约说明 |
| [document/api/openapi.yaml](document/api/openapi.yaml) | OpenAPI 3.0.3 规范文件 |
| [document/architecture/03_系统架构设计说明书_campus-market_v1.0.md](document/architecture/03_系统架构设计说明书_campus-market_v1.0.md) | 系统架构设计说明书 |
| [document/database/05_数据库设计说明书_campus-market_v1.0.md](document/database/05_数据库设计说明书_campus-market_v1.0.md) | 数据库表与索引设计说明书 |
