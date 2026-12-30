-- =====================================================================
-- campus-market 校园集市 · 全量建表脚本  v1.0
-- 目标库：campus_market    数据库：MySQL 8.0.27
-- 字符集：utf8mb4 / utf8mb4_0900_ai_ci（8.0 原生，忽略大小写与重音）
-- 金额：DECIMAL(10,2)，禁止浮点；时间：DATETIME（字面量存储，不随时区跳变）
-- 幂等：全部 CREATE TABLE IF NOT EXISTS，可重复执行
-- 分片：单文件按「基础域 / 商品域 / 触达域 / 后台域」顺序建表，无跨域外键
-- 纯信息撮合模式（feature/no-payment）：交易域（订单/支付/退款/结算/钱包）已随 Flyway V9 删除
-- =====================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ---------------------------------------------------------------------
-- 1. 基础域
-- ---------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `ct_school` (
  `id`          INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name`        VARCHAR(64)  NOT NULL                COMMENT '学校全称',
  `short_name`  VARCHAR(32)  NOT NULL DEFAULT ''     COMMENT '简称，如「北大」',
  `province`    VARCHAR(32)  NOT NULL                COMMENT '省份',
  `city`        VARCHAR(32)  NOT NULL DEFAULT ''     COMMENT '城市',
  `pinyin`      VARCHAR(64)  NOT NULL DEFAULT ''     COMMENT '拼音首字母串，用于字母索引与搜索',
  `sort`        INT          NOT NULL DEFAULT 0      COMMENT '排序值，越小越前',
  `is_hot`      TINYINT      NOT NULL DEFAULT 0      COMMENT '是否热门推荐 0否 1是',
  `status`      TINYINT      NOT NULL DEFAULT 0      COMMENT '0正常 1停用（停用后不可选、不可交易）',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_name` (`name`),
  KEY `idx_province_sort` (`province`, `sort`),
  KEY `idx_pinyin` (`pinyin`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学校（隔离根）';

CREATE TABLE IF NOT EXISTS `ct_category` (
  `id`          INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `parent_id`   INT UNSIGNED NOT NULL DEFAULT 0      COMMENT '父级 ID，0 表示一级分类（本期只做一级）',
  `name`        VARCHAR(32)  NOT NULL                COMMENT '分类名',
  `icon`        VARCHAR(255) NOT NULL DEFAULT ''     COMMENT '图标标识或 URL',
  `sort`        INT          NOT NULL DEFAULT 0      COMMENT '排序值',
  `status`      TINYINT      NOT NULL DEFAULT 0      COMMENT '0启用 1停用',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_parent_name` (`parent_id`, `name`),
  KEY `idx_parent_sort` (`parent_id`, `sort`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品分类';

CREATE TABLE IF NOT EXISTS `ct_user` (
  `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `openid`          VARCHAR(64)  NOT NULL                COMMENT '微信 openid，一 openid 一用户',
  `unionid`         VARCHAR(64)  NULL DEFAULT NULL       COMMENT '微信 unionid，可空',
  `nickname`        VARCHAR(64)  NOT NULL DEFAULT ''     COMMENT '昵称',
  `avatar`          VARCHAR(255) NOT NULL DEFAULT ''     COMMENT '头像 URL',
  `school_id`       INT UNSIGNED NULL DEFAULT NULL       COMMENT '当前学校，未选校为 NULL',
  `phone_cipher`    VARBINARY(255) NULL DEFAULT NULL     COMMENT '手机号密文（AES-256-GCM：12B IV + 密文 + 16B Tag）',
  `phone_hash`      CHAR(64)     NULL DEFAULT NULL       COMMENT '手机号 SHA-256(phone+pepper)，用于查重与登录匹配',
  `phone_tail`      CHAR(4)      NULL DEFAULT NULL       COMMENT '手机号后 4 位，列表脱敏展示用，避免解密',
  `wechat`          VARCHAR(64)  NOT NULL DEFAULT ''     COMMENT '微信号（资料中心，发布商品自动带入，v1.7）',
  `qq`              VARCHAR(32)  NOT NULL DEFAULT ''     COMMENT 'QQ 号（资料中心，发布商品自动带入，v1.7）',
  `status`          TINYINT      NOT NULL DEFAULT 0      COMMENT '0正常 1封禁 2已注销',
  `alert_enabled`   TINYINT      NOT NULL DEFAULT 1      COMMENT '提醒总开关 1开 0关；只影响订阅类提醒，业务系统消息不受影响',
  `agreement_version` VARCHAR(16) NOT NULL DEFAULT ''    COMMENT '已同意的协议版本，空=未同意；与 ct_config mk.site.agreement.version 比对',
  `agreement_time`  DATETIME     NULL DEFAULT NULL       COMMENT '最近一次同意协议时间（合规留痕，争议时举证）',
  `last_login_time` DATETIME     NULL DEFAULT NULL       COMMENT '最近登录时间',
  `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_openid` (`openid`),
  UNIQUE KEY `uk_phone_hash` (`phone_hash`),
  KEY `idx_school` (`school_id`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户';


-- ---------------------------------------------------------------------
-- 2. 商品域
-- ---------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `ct_product` (
  `id`                   BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `school_id`            INT UNSIGNED    NOT NULL                COMMENT '归属学校，创建后不可改（BR-07）',
  `seller_id`            BIGINT UNSIGNED NOT NULL                COMMENT '卖家用户 ID',
  `category_id`          INT UNSIGNED    NOT NULL                COMMENT '一级分类 ID',
  `title`                VARCHAR(60)     NOT NULL                COMMENT '标题，业务限 2-40 字',
  `description`          VARCHAR(1200)   NOT NULL DEFAULT ''     COMMENT '描述，业务限 10-1000 字',
  `price`                DECIMAL(10,2)   NOT NULL                COMMENT '售价（0 表示面议）',
  `orig_price`           DECIMAL(10,2)   NULL DEFAULT NULL       COMMENT '购入价，仅 > price 时展示「购入价」参考',
  `cond_level`           TINYINT         NOT NULL DEFAULT 2      COMMENT '成色 1全新 2几乎全新 3轻微使用 4明显使用',
  `cover_url`            VARCHAR(255)    NOT NULL DEFAULT ''     COMMENT '封面图 URL（= sort 最小的图片）',
  `image_count`          TINYINT         NOT NULL DEFAULT 0      COMMENT '图片数量 1-9',
  `delivery_type`        TINYINT         NOT NULL DEFAULT 0      COMMENT '交付方式 0面交 1校内自提点',
  `meet_place`           VARCHAR(64)     NOT NULL DEFAULT ''     COMMENT '约见/自提地点',
  `contact_phone_cipher` VARBINARY(255)  NULL DEFAULT NULL       COMMENT '联系手机号密文',
  `contact_phone_tail`   CHAR(4)         NULL DEFAULT NULL       COMMENT '联系手机号后 4 位',
  `contact_wechat`       VARCHAR(64)     NOT NULL DEFAULT ''     COMMENT '微信号',
  `contact_qq`           VARCHAR(24)     NOT NULL DEFAULT ''     COMMENT 'QQ 号',
  `status`               TINYINT         NOT NULL DEFAULT 0      COMMENT '0在售 1已下架 3已售出 4违规下架 5已删除（交易中 2 已废弃，存量由 V9 回填为 1）',
  `status_reason`        VARCHAR(200)    NOT NULL DEFAULT ''     COMMENT '违规下架/驳回原因',
  `view_count`           INT UNSIGNED    NOT NULL DEFAULT 0      COMMENT '浏览量（异步累加）',
  `favorite_count`       INT UNSIGNED    NOT NULL DEFAULT 0      COMMENT '收藏数',
  `rank_time`            DATETIME        NOT NULL                COMMENT '排序时间 = 发布时间 + 分享加权（上限 +48h），首页按此倒序',
  `onsale_time`          DATETIME        NULL DEFAULT NULL       COMMENT '最近一次上架时间',
  `sold_time`            DATETIME        NULL DEFAULT NULL       COMMENT '售出时间（卖家手动标记已售出时写入）',
  `create_time`          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_school_status_rank` (`school_id`, `status`, `rank_time`),
  KEY `idx_school_cat_status_rank` (`school_id`, `category_id`, `status`, `rank_time`),
  KEY `idx_seller_status` (`seller_id`, `status`, `create_time`),
  KEY `idx_school_sold` (`school_id`, `category_id`, `status`, `sold_time`),
  CONSTRAINT `chk_product_price` CHECK (`price` >= 0),
  CONSTRAINT `chk_product_orig` CHECK (`orig_price` IS NULL OR `orig_price` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品';

CREATE TABLE IF NOT EXISTS `ct_product_image` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `product_id`  BIGINT UNSIGNED NOT NULL                COMMENT '商品 ID',
  `url`         VARCHAR(255)    NOT NULL                COMMENT '图片 URL（相对路径 /mk/upload/...）',
  `thumb_url`   VARCHAR(255)    NOT NULL DEFAULT ''     COMMENT '缩略图 URL',
  `sort`        TINYINT         NOT NULL DEFAULT 0      COMMENT '顺序，0 为封面',
  `width`       SMALLINT UNSIGNED NULL DEFAULT NULL     COMMENT '宽（px）',
  `height`      SMALLINT UNSIGNED NULL DEFAULT NULL     COMMENT '高（px）',
  `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_product_sort` (`product_id`, `sort`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品图片';


-- ---------------------------------------------------------------------
-- 3. 触达域（消息 / 收藏 / 求购 / 订阅 / 提醒 / 分享 / AI）
-- ---------------------------------------------------------------------

-- 联系方式查看留痕（档 5 O07 起用；V3__contact_view.sql 是同一张表的增量迁移）
-- 纯信息撮合后仅求购复用（biz_type=WANTED）；历史 ORDER 记录由 V9 清理
CREATE TABLE IF NOT EXISTS `ct_contact_view` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `biz_type`    VARCHAR(16)     NOT NULL                COMMENT '业务类型 WANTED（ORDER 已随纯信息撮合下线）',
  `biz_id`      BIGINT UNSIGNED NOT NULL                COMMENT '业务主键（求购 ID）',
  `viewer_id`   BIGINT UNSIGNED NOT NULL                COMMENT '查看人 ID',
  `viewed_id`   BIGINT UNSIGNED NOT NULL                COMMENT '被查看人 ID',
  `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '查看时间',
  PRIMARY KEY (`id`),
  KEY `idx_biz` (`biz_type`, `biz_id`, `create_time`),
  KEY `idx_viewer_type_time` (`viewer_id`, `biz_type`, `create_time`),
  KEY `idx_viewed_time` (`viewed_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='联系方式查看留痕（争议举证 / 频次统计）';

CREATE TABLE IF NOT EXISTS `ct_message` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`     BIGINT UNSIGNED NOT NULL                COMMENT '接收人 ID',
  `type`        TINYINT         NOT NULL DEFAULT 1      COMMENT '1业务 2系统 3提醒',
  `title`       VARCHAR(80)     NOT NULL                COMMENT '标题',
  `content`     VARCHAR(500)    NOT NULL                COMMENT '正文',
  `biz_type`    VARCHAR(20)     NOT NULL DEFAULT ''     COMMENT '业务类型 PRODUCT/WANTED',
  `biz_id`      BIGINT UNSIGNED NULL DEFAULT NULL       COMMENT '业务主键，点击跳转用',
  `is_read`     TINYINT         NOT NULL DEFAULT 0      COMMENT '0未读 1已读',
  `read_time`   DATETIME        NULL DEFAULT NULL       COMMENT '阅读时间',
  `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_read_time` (`user_id`, `is_read`, `create_time`),
  KEY `idx_user_type_time` (`user_id`, `type`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内消息';

CREATE TABLE IF NOT EXISTS `ct_favorite` (
  `id`                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`             BIGINT UNSIGNED NOT NULL                COMMENT '用户 ID',
  `product_id`          BIGINT UNSIGNED NOT NULL                COMMENT '商品 ID',
  `price_on_favorite`   DECIMAL(10,2)   NOT NULL                COMMENT '收藏时价格，展示「收藏时 ¥X」',
  `alert_base_price`    DECIMAL(10,2)   NULL DEFAULT NULL       COMMENT '上次提醒时的价格，用于 7 天去重',
  `last_alert_time`     DATETIME        NULL DEFAULT NULL       COMMENT '上次降价提醒时间',
  `create_time`         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_product` (`user_id`, `product_id`),
  KEY `idx_product` (`product_id`),
  KEY `idx_user_time` (`user_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='收藏（同时是降价订阅）';

CREATE TABLE IF NOT EXISTS `ct_wanted` (
  `id`                   BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `school_id`            INT UNSIGNED    NOT NULL                COMMENT '归属学校，创建后不可改（BR-12）',
  `user_id`              BIGINT UNSIGNED NOT NULL                COMMENT '发布人 ID',
  `category_id`          INT UNSIGNED    NOT NULL                COMMENT '分类 ID',
  `title`                VARCHAR(60)     NOT NULL                COMMENT '想要什么，业务限 2-40 字',
  `budget_min`           DECIMAL(10,2)   NULL DEFAULT NULL       COMMENT '预算下限，可空',
  `budget_max`           DECIMAL(10,2)   NULL DEFAULT NULL       COMMENT '预算上限，可空（空表示面议）',
  `cond_level`           TINYINT         NULL DEFAULT NULL       COMMENT '成色要求，空表示不限',
  `delivery_type`        TINYINT         NOT NULL DEFAULT 0      COMMENT '0面交 1自提点',
  `description`          VARCHAR(300)    NOT NULL DEFAULT ''     COMMENT '补充说明，限 200 字',
  `contact_phone_cipher` VARBINARY(255)  NULL DEFAULT NULL       COMMENT '联系手机号密文',
  `contact_phone_tail`   CHAR(4)         NULL DEFAULT NULL       COMMENT '联系手机号后 4 位',
  `contact_wechat`       VARCHAR(64)     NOT NULL DEFAULT ''     COMMENT '微信号',
  `contact_qq`           VARCHAR(24)     NOT NULL DEFAULT ''     COMMENT 'QQ 号',
  `status`               TINYINT         NOT NULL DEFAULT 0      COMMENT '0有效 1已解决 2已过期 3已关闭 4违规下架',
  `expire_time`          DATETIME        NOT NULL                COMMENT '过期时间（发布 +15 天）',
  `view_count`           INT UNSIGNED    NOT NULL DEFAULT 0      COMMENT '浏览数',
  `contact_count`        INT UNSIGNED    NOT NULL DEFAULT 0      COMMENT '联系方式被查看次数',
  `resolve_time`         DATETIME        NULL DEFAULT NULL       COMMENT '标记已解决时间',
  `close_reason`         VARCHAR(100)    NOT NULL DEFAULT ''     COMMENT '关闭/下架原因',
  `create_time`          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_school_status_time` (`school_id`, `status`, `create_time`),
  KEY `idx_school_cat_status` (`school_id`, `category_id`, `status`, `create_time`),
  KEY `idx_user_status` (`user_id`, `status`),
  KEY `idx_status_expire` (`status`, `expire_time`),
  CONSTRAINT `chk_wanted_budget` CHECK ((`budget_max` IS NULL AND `budget_min` IS NULL) OR (`budget_max` IS NOT NULL AND `budget_max` > 0 AND (`budget_min` IS NULL OR `budget_max` >= `budget_min`)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='求购（第二类供给，无订单无资金）';

CREATE TABLE IF NOT EXISTS `ct_subscription` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`     BIGINT UNSIGNED NOT NULL                COMMENT '用户 ID',
  `type`        TINYINT         NOT NULL                COMMENT '1关键词 2分类 3收藏降价 4求购命中',
  `target_id`   BIGINT UNSIGNED NULL DEFAULT NULL       COMMENT '分类 ID 或求购 ID；关键词为空',
  `keyword`     VARCHAR(24)     NULL DEFAULT NULL       COMMENT '关键词，2-20 字',
  `school_id`   INT UNSIGNED    NOT NULL                COMMENT '所属学校，隔离匹配用',
  `enabled`     TINYINT         NOT NULL DEFAULT 1      COMMENT '0关闭 1开启',
  `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_type_target` (`user_id`, `type`, `target_id`),
  UNIQUE KEY `uk_user_type_keyword` (`user_id`, `type`, `keyword`),
  KEY `idx_school_type_target` (`school_id`, `type`, `target_id`, `enabled`),
  KEY `idx_user_type` (`user_id`, `type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='提醒订阅';

CREATE TABLE IF NOT EXISTS `ct_alert_log` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`     BIGINT UNSIGNED NOT NULL                COMMENT '接收人 ID',
  `biz_type`    TINYINT         NOT NULL                COMMENT '1上新 2降价 3求购命中',
  `biz_id`      BIGINT UNSIGNED NOT NULL                COMMENT '触发对象 ID（商品/求购）',
  `channel`     TINYINT         NOT NULL DEFAULT 1      COMMENT '1站内 2微信订阅消息',
  `result`      TINYINT         NOT NULL DEFAULT 1      COMMENT '1成功 2失败 3被频控跳过 4免打扰顺延',
  `send_date`   DATE            NOT NULL                COMMENT '发送日期，按日计数用',
  `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_biz_time` (`user_id`, `biz_type`, `biz_id`, `create_time`),
  KEY `idx_user_date_channel` (`user_id`, `send_date`, `channel`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='提醒发送记录（频控与去重依据）';

CREATE TABLE IF NOT EXISTS `ct_wx_quota` (
  `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`       BIGINT UNSIGNED NOT NULL                COMMENT '用户 ID',
  `template_key`  VARCHAR(32)     NOT NULL                COMMENT '模板标识 PAY_SUCCESS/TO_CONFIRM/REFUND_RESULT/SETTLE_ARRIVE',
  `remain_cnt`    SMALLINT        NOT NULL DEFAULT 0      COMMENT '剩余可推送次数（一次性订阅，用户每授权一次 +1）',
  `last_auth_time` DATETIME       NULL DEFAULT NULL       COMMENT '最近一次授权时间',
  `create_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_template` (`user_id`, `template_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='微信一次性订阅消息额度';

CREATE TABLE IF NOT EXISTS `ct_product_share` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `product_id`  BIGINT UNSIGNED NOT NULL                COMMENT '商品 ID',
  `user_id`     BIGINT UNSIGNED NOT NULL                COMMENT '分享人 ID',
  `channel`     VARCHAR(16)     NOT NULL DEFAULT ''     COMMENT 'FRIEND/TIMELINE/COPY_LINK',
  `boost_until` DATETIME        NULL DEFAULT NULL       COMMENT '本次加权截止时间',
  `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_product_time` (`product_id`, `create_time`),
  KEY `idx_user_time` (`user_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='分享记录（曝光加权依据）';

CREATE TABLE IF NOT EXISTS `ct_ai_log` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`     BIGINT UNSIGNED NOT NULL                COMMENT '用户 ID',
  `scene`       TINYINT         NOT NULL DEFAULT 1      COMMENT '1图生文 2价格参考',
  `model`       VARCHAR(48)     NOT NULL DEFAULT ''     COMMENT '模型标识',
  `cost_ms`     INT UNSIGNED    NOT NULL DEFAULT 0      COMMENT '耗时（毫秒）',
  `success`     TINYINT         NOT NULL DEFAULT 1      COMMENT '1成功 0失败',
  `fallback`    TINYINT         NOT NULL DEFAULT 0      COMMENT '1发生降级（规则模板兜底）',
  `fail_reason` VARCHAR(200)    NOT NULL DEFAULT ''     COMMENT '失败原因',
  `send_date`   DATE            NOT NULL                COMMENT '调用日期，按日限额统计',
  `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_date` (`user_id`, `send_date`),
  KEY `idx_scene_date` (`scene`, `send_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI 调用日志（成本与失败率）';

-- ---------------------------------------------------------------------
-- 4. 后台域
-- ---------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `ct_role` (
  `id`          INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `code`        VARCHAR(32)  NOT NULL                COMMENT '角色编码 SUPER_ADMIN/SCHOOL_ADMIN/CS/FINANCE',
  `name`        VARCHAR(32)  NOT NULL                COMMENT '角色名',
  `perm_json`   JSON         NULL                    COMMENT '权限码数组',
  `status`      TINYINT      NOT NULL DEFAULT 0      COMMENT '0启用 1停用',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='管理员角色';

CREATE TABLE IF NOT EXISTS `ct_admin` (
  `id`              INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username`        VARCHAR(32)  NOT NULL                COMMENT '登录名',
  `password`        CHAR(60)     NOT NULL                COMMENT 'BCrypt 密文',
  `real_name`       VARCHAR(32)  NOT NULL DEFAULT ''     COMMENT '姓名',
  `role_id`         INT UNSIGNED NOT NULL                COMMENT '角色 ID',
  `school_id`       INT UNSIGNED NULL DEFAULT NULL       COMMENT '限定学校，NULL 表示全平台',
  `status`          TINYINT      NOT NULL DEFAULT 0      COMMENT '0启用 1停用',
  `last_login_time` DATETIME     NULL DEFAULT NULL       COMMENT '最近登录时间',
  `last_login_ip`   VARCHAR(45)  NULL DEFAULT NULL       COMMENT '最近登录 IP',
  `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  KEY `idx_role` (`role_id`),
  KEY `idx_school` (`school_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='后台管理员';

CREATE TABLE IF NOT EXISTS `ct_config` (
  `id`           INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `config_key`   VARCHAR(64)  NOT NULL                COMMENT '配置键，全局唯一',
  `config_value` VARCHAR(500) NOT NULL DEFAULT ''     COMMENT '配置值（统一字符串存储，按 value_type 解析）',
  `value_type`   VARCHAR(16)  NOT NULL DEFAULT 'STRING' COMMENT 'STRING/INT/DECIMAL/BOOL/JSON',
  `remark`       VARCHAR(200) NOT NULL DEFAULT ''     COMMENT '说明',
  `update_by`    VARCHAR(32)  NOT NULL DEFAULT ''     COMMENT '最后修改人',
  `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_config_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统参数（键唯一，禁止重复行）';

-- ---------------------------------------------------------------------
-- 5. 后台操作日志（管理端关键动作留痕，FR-710）
-- ---------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `ct_admin_log` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `admin_id`    INT UNSIGNED    NOT NULL                COMMENT '管理员 ID',
  `action`      VARCHAR(32)     NOT NULL                COMMENT '审核/下架/改配置',
  `target_type` VARCHAR(20)     NOT NULL DEFAULT ''     COMMENT '对象类型',
  `target_id`   BIGINT UNSIGNED NULL DEFAULT NULL       COMMENT '对象 ID',
  `before_json` JSON            NULL                    COMMENT '变更前',
  `after_json`  JSON            NULL                    COMMENT '变更后',
  `ip`          VARCHAR(45)     NOT NULL DEFAULT ''     COMMENT '来源 IP',
  `ua`          VARCHAR(255)    NOT NULL DEFAULT ''     COMMENT 'User-Agent',
  `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_admin_time` (`admin_id`, `create_time`),
  KEY `idx_target` (`target_type`, `target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='后台操作日志';

SET FOREIGN_KEY_CHECKS = 1;

-- =====================================================================
-- 建表清单（18 张）
--   基础域：ct_school / ct_category / ct_user
--   商品域：ct_product / ct_product_image
--   触达域：ct_contact_view / ct_message / ct_favorite / ct_wanted / ct_subscription /
--           ct_alert_log / ct_wx_quota / ct_product_share / ct_ai_log
--   后台域：ct_role / ct_admin / ct_config / ct_admin_log
-- 交易域（ct_order / ct_order_log / ct_order_proof / ct_payment / ct_refund /
--         ct_settlement / ct_user_wallet）已在纯信息撮合改造中由 Flyway V9 删除
-- =====================================================================
