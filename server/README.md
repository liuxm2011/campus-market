# campus-market 后端

JDK 17 + Spring Boot 3.5.16 + MyBatis 3.0.4 + HikariCP + Flyway，模块化单体（单 JVM）。

## 模块划分

| 模块 | 职责 | 依赖 |
| --- | --- | --- |
| `cm-common` | 共享内核：`Result` / `ErrorCode` / `PageResult` / `MoneyUtil` | 只有 jackson-annotations，**不依赖 Web** |
| `cm-app` | 运行体：`module/system`（账号、学校、参数）、`module/market`（商品、收藏、上传）、`module/wanted`（求购）、`module/message`（消息/订阅/提醒）、`module/ai`、`module/admin` | 依赖 `cm-common` |

为什么 `cm-common` 不引 Web：金额工具与错误码是纯函数，任何一层（定时任务、消息分发）
都要用，一旦它依赖 `HttpServletRequest` 就只能在 Web 线程里用了。

## 本地运行

```bash
# 1. 建隧道连服务器 MySQL（本地没有独立库时）
ssh -N -L 13306:127.0.0.1:3306 root@101.37.78.97

# 2. 编译 + 单测
mvn clean package

# 3. 启动（local profile 默认连 127.0.0.1:13306）
MK_DB_USER=mk MK_DB_PASSWORD='***' MK_DB_NAME=campus_market \
  java -jar cm-app/target/campus-market.jar

# 4. 冒烟
curl --noproxy '*' http://127.0.0.1:8082/api/health
curl --noproxy '*' http://127.0.0.1:8082/api/configs/public
```

> `curl` 一定带 `--noproxy '*'`：本机配了代理时，`127.0.0.1` 也会被代理接管，
> 表现为「日志显示启动成功但 curl 空响应」，很容易误判成应用没起来。

## 路径约定

```
对外：https://hyfastservice.com/mk/api/configs/public
                    └─ nginx 剥掉 /mk ─┘└─ context-path ─┘
容器内：http://127.0.0.1:8082/api/configs/public
Controller 里写：@RequestMapping("/configs")
```

**Controller 里绝不写 `/mk` 或 `/api`**，那是网关与 context-path 的事。

## 数据库迁移

- 表结构唯一真相：`sql/schema.sql`；初始数据：`sql/data.sql`
- 迁移文件：`cm-app/src/main/resources/db/migration/V1__baseline.sql`（**生成物，勿手改**）
- 重新生成：`python3 ../sql/gen_flyway_baseline.py`
- 新增变更：加 `V2__xxx.sql`、`V3__xxx.sql`，**不许改已执行过的文件**

三种环境的执行行为：

| 环境 | 行为 |
| --- | --- |
| 空库（本地/新环境） | 执行 V1，一次建出 18 表 + 初始数据 |
| 生产已有库 | `baseline-on-migrate` + `baseline-version=1` → 只写基线记录，跳过 V1；**再执行 V2~V9**（V9 删除 7 张交易表） |
| 已迁移过 | 只执行版本号更大的新文件 |

## 单测原则

**单测不许连库、不许起 Spring 容器**。`MoneyUtilTest` 与错误码/游标/JWT 等纯函数用例必须能在一秒内跑完，
否则没人会在改完代码后跑它。

## 运维命令

```bash
# 容器健康检查必须用 liveness（整体 health 在 Redis 抖动时是 DOWN，会引发连环重启）
curl -f http://127.0.0.1:8082/api/actuator/health/liveness

# 看迁移历史
docker exec -i mk-mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot campus_market \
  -e "SELECT installed_rank,version,description,success FROM mk_schema_history"'
```
