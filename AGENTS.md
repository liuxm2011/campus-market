# 交接记录（HANDOFF.md）

- 每次新开对话或由其他智能体接手本项目时，先阅读根目录 [HANDOFF.md](HANDOFF.md)，对齐当前运行态、已知部署坑位、最近变更和待办项。
- 每次完成代码修改、Bug 修复、数据库迁移或服务器发布后，必须在 `HANDOFF.md` 的「变更交接日志」顶部追加一条记录（含日期、commit、改动内容、涉及文件、验证结果、线上部署状态），并同步更新「当前运行态」和「待办与未决项」。
- 严禁在 `HANDOFF.md` 中写入密码、私钥、Token、AppSecret 或 API Key 等敏感凭证。

# 凭证与服务器资料（Notion）

- 开发相关的所有凭证信息、服务器信息等重要资料，存放在仓库所有者的 Notion 中（路径：`账号与服务配置 / 小短工`）。
- 需要查找相关资料时，可在本机通过 Notion MCP 进行查询（如 `notion-search` / `notion-fetch`）。
- 查询到的任何密码、私钥、Token、AppSecret、API Key 等敏感凭证严禁写入仓库文件、`HANDOFF.md`、提交日志或直接回显到聊天回复中。

# 假数据登记与变更规范（强制）

- 全库假数据（种子/演示/测试用户、商品、图片、需求）的单一真相源为 [sql/mock-data-registry.md](sql/mock-data-registry.md)。
- 以后任何**新增、修改或统一删除**假数据，都必须**先在 `sql/mock-data-registry.md` 中登记或改状态**，再生成/执行对应的数据库 SQL，最后回填实际 ID、状态与日期。严禁绕过该表直接对数据库增删假数据，严禁误删真实用户（`oKZBb7...` 等）。

# 小程序皮肤管理

- 修改小程序页面、主题图片、原生导航栏或自定义底栏前，读取 [皮肤清单](design/xiaoduangong/themes/skin-manifest.json) 和 [营地篝火方案](design/xiaoduangong/themes/campfire-ui-plan.md)。
- 增加、移除或改名 `miniprogram/app.json` 中的路由时，同步更新清单 `pages`。底栏有变化时，同步检查原生注册、自定义底栏和清单的 `tabBar`。分包页同样登记。
- `applied` 记录已经核对的主题。空数组表示待接入。登记完成前检查主题类、原生页头、列表和空状态。新增主题时登记徽章、样式和运行图目录，逐页核对后再加到 `applied`。
- `assets` 记录页面各主题共用的图片文件名。新图、删除或改名时一并更新页面引用和清单。图片母图保存在设计目录，小程序使用压缩后的运行图。
- 修改后从仓库根目录运行 `node tools/check-miniapp-skin.js`。交付整个主题时再运行 `node tools/check-miniapp-skin.js --theme <主题 ID> --complete`，并在微信模拟器核对页面、底栏及实际图片。
