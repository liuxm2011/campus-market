# 任务进度跟踪

| 状态 | 任务描述 | 涉及文档 | 最后更新时间 |
| :--- | :--- | :--- | :--- |
| ✅ | 微信商家支付全链路重构（历史方案，已于 v2.0 切换为纯信息撮合） | `document/design/payment-migration-plan_2026-10-27.md` | 2026-10-27 |
| ✅ | 纯信息撮合 v2.0 统一合流：合入 Aliyun `aliyun-feature-payment`（V9–V13 迁移、纯撮合后端与管理端、17 页小程序、品牌分享卡、资料联系方式自动带入、恢复 `UploadController`），保留小短弓「营地篝火」皮肤、技能发布与本地演示服务/Docker Compose | `README.md`、`Frontend.md`、`miniprogram/README.md`、`design/xiaoduangong/themes/skin-manifest.json` | 2026-12-30 |
| ✅ | 安全与提审合规加固：补齐管理员自助改密与超管重置密码、管理端独立 24h JWT、X-Real-IP 审计、WxApiClient Redis 读降级、ContentGuard 去违禁词回显；修复管理端学校选择/配置原值对照/看板标签与泄漏；新增 agreement/privacy 静态页；修复小程序举报入口、协议隐私区分、选校客服按钮与登录半态 | `deploy/legal/`、`deploy/nginx-campus-market.conf`、`admin/src/views/`、`miniprogram/pages/` | 2026-12-30 |
| ⏳ | 营地篝火皮肤剩余 8 页接入（选校、分类、搜索、商品详情、需求详情、提醒设置、协议、登录）及体验版全链路验收 | `design/xiaoduangong/themes/skin-manifest.json` | 2026-12-30 |
