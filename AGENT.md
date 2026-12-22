# AGENT.md — 项目接手说明

> 给任何接手的 Agent（或你自己）看的第一份文件。
> 最后更新：2026-12-22
> 仓库根目录：`D:\TestProject`
> GitHub 仓库：https://github.com/zheng-sijin/campus-course-selection
> 当前开发分支：`backend/dev`（前端阶段：`frontend/dev`；集成：`main`）
> Issue 看板：[项目笔记 #1](https://github.com/zheng-sijin/campus-course-selection/issues/1) · [接口文档总览 #2](https://github.com/zheng-sijin/campus-course-selection/issues/2) · [Step 1 契约 #3](https://github.com/zheng-sijin/campus-course-selection/issues/3)
> 本地项目笔记：[PROJECT_NOTES.md](./PROJECT_NOTES.md) · Step 方案：[docs/plans/README.md](./docs/plans/README.md)

---

## 0. 三十秒版本

- **项目**：校园课程抢选平台（SpringBoot 3 + Vue 3 + MySQL + Redis），本科毕设 / 求职项目
- **当前阶段**：Step 0 骨架、**Step 1 认证与权限闭环** 均已完成（2026-12-22）；**已暂停**，下一步 Step 2 需先提交任务拆分与开发方案、经用户确认后再开发
- **架构**：**模块化单体**，不拆微服务（见 `docs/adr/0001`）
- **开发顺序**：严格按 `docs/04-分步实施计划.md` 的 Step 0→13，一次只做一个
- **开发流程（2026-12-22 起）**：每个 Step 先拆成 1~2 个接口的小任务 → 写 `docs/plans/step-N-方案.md` → **用户确认方案后**才写代码；详细见 §7.0
- **验收**：每一步都要跑通该 Step 的验收命令，并更新本文件 §8 与 `docs/04` 的勾选
- **GitHub 协作**：前后端分离、后端先行；**每次提交后**必须维护接口文档 Issue 与项目笔记 Issue，见 `docs/GITHUB-WORKFLOW.md`
- **最重要的一句话**：先读 `docs/01-技术方案.md` 与对应 Step，再动代码；不要凭直觉加框架

---

## 1. 项目是什么

面向高校的**高并发选课系统**：

- 学生在选课洪峰下抢有限名额，系统要保证**不超卖**且**不违反培养约束**（时间冲突、学分上限、先修课、同课多班）
- 关键技术：Redis + Lua 预扣、Redis Stream 削峰、消费端幂等与对账、Caffeine + Redis 两级缓存、令牌桶限流、JWT + RBAC、LLM 选课顾问
- 交付目标：可运行系统 + 压测数据 + 完整文档 + 可答辩

设计文档是"为什么"，分步计划是"做什么"，本文件是"怎么接手"。

---

## 2. 当前状态

**完成情况**

| Step | 名称 | 状态 |
|---|---|---|
| 0 | 项目骨架 | ✅ 已完成 |
| 1 | 认证与权限闭环 | ✅ 已完成（2026-12-22） |
| 2 | 基础数据与教学班 | ⬜ 待开始 |
| 3 | 选课核心（串行正确版） | ⬜ 待开始 |
| 4 | Redis 预扣减 | ⬜ 待开始 |
| 5 | 异步落库与最终一致 | ⬜ 待开始 |
| 6 | 缓存与查询优化 | ⬜ 待开始 |
| 7 | 限流与降级 | ⬜ 待开始 |
| 8 | 可观测性 | ⬜ 待开始 |
| 9 | AI 选课顾问 | ⬜ 待开始 |
| 10 | 候补队列 | ⬜ 待开始 |
| 11 | 前端功能完善 | ⬜ 待开始 |
| 12 | 测试与压测 | ⬜ 待开始 |
| 13 | 工程化交付 | ⬜ 待开始 |

**最近一次验证（2026-12-22，Step 1 验收）**

| 项 | 结果 |
|---|---|
| `mvn -B -ntp -DskipTests package` | ✅ BUILD SUCCESS |
| `mvn -B -ntp test` | ✅ **113 tests passed**（0 failures / 0 errors） |
| `scripts/smoke-step1.ps1` | ✅ **85 passed / 0 failed**（真实后端 + DB/Redis） |
| `cd frontend; npm run build` | ✅ vue-tsc + vite build 通过（约 10.5s） |
| MySQL/Redis 容器 | ✅ healthy（3307 / 6380） |
| Flyway V1/V2/V3 | ✅ 24 张表 + 种子数据 + `sys_operation_log.resource` 执行成功 |
| 登录 / 刷新轮换 / 旧 refresh 重放 | ✅ 返回 refreshToken；旧 refresh → 40100；旧 access 仍有效（已知限制） |
| 登出 / 黑名单 / refresh 吊销 | ✅ 原 access → HTTP 401 + 40100；重复登出 HTTP 401 |
| 失败锁定 | ✅ 前 5 次 40101；第 6 次 40102；lock TTL 900s；清锁后恢复 |
| 菜单 `/auth/menus` | ✅ admin 6 / student 3 / teacher 2 个节点；父节点禁用不返回子节点 |
| 用户管理 / 角色 | ✅ 分页/筛选/创建/重复 40103/自禁用 40104/启禁用；student 访问 /users → HTTP 200 + 40300 |
| 登录/操作日志 | ✅ `sys_login_log` 与 `sys_operation_log` 有记录；`password` 脱敏为 `***`；`resource` 落库 |
| `/api/actuator/health` | ✅ UP（db/redis UP） |
| `/api/v3/api-docs`、`/api/swagger-ui/index.html` | ✅ 200 |

> 验收后数据库状态：`sys_user`=4、`course`=8，无 smoke 用户/课程残留；**保留验收产生的 `sys_login_log` / `sys_operation_log` 审计记录**。需要干净库时 `docker compose down -v && docker compose up -d` 重建。

**GitHub 协作（2026-12-22 建立）**

| 项 | 内容 |
|---|---|
| 仓库 | https://github.com/zheng-sijin/campus-course-selection（public） |
| 分支 | `main` 集成；`backend/dev` 后端；`frontend/dev` 前端（后端完成后切出） |
| 接口文档 | [#2 总览与索引](https://github.com/zheng-sijin/campus-course-selection/issues/2) + 各 Step 的 `api-doc` Issue（Step 1 = #3，已 `api-ready`） |
| 项目笔记 | [#1 接手须知与开发日志](https://github.com/zheng-sijin/campus-course-selection/issues/1)（每次提交更新 + 评论） |
| 操作手册 | `docs/GITHUB-WORKFLOW.md`；Issue 维护脚本 `scripts/github/issue.mjs`；验收脚本 `scripts/smoke-step1.ps1` |

**下一步：** Step 2 基础数据与教学班管理——**尚未开始、已暂停**；需先提交 `docs/plans/step-2-方案.md` 并经用户确认，之后才创建 Step 2 契约 Issue 与开发任务。入口 Prompt 见 §7.2。

---

## 3. 快速开始

### 3.1 依赖

| 工具 | 版本 | 说明 |
|---|---|---|
| JDK | 17 | `JAVA_HOME=C:\Program Files\Java\jdk-17.0.19+10`；**PATH 上的 `java` 是 8，不要直接用** |
| Maven | 3.9.9 | `D:\apache-maven-3.9.9`；本地仓库 `D:\m2\repository` |
| Node | 22.23.3 | npm 10.9.9，registry 为 npmmirror |
| Docker | 29.x | 本机已有 `mysql:8.0.33`、`redis:7` 镜像 |
| Git | 已配置 | 仓库在 `D:\TestProject` |

### 3.2 启动

```powershell
cd D:\TestProject

# 1. 起依赖（MySQL 3307 / Redis 6380）
docker compose up -d
docker compose ps            # 期望两个 healthy

# 2. 起后端（自动执行 Flyway）
cd backend
mvn -B -ntp spring-boot:run  # 等价于 profile=dev，端口 8080，前缀 /api
# 健康检查：http://localhost:8080/api/actuator/health

# 3. 起前端（另开终端）
cd ..\frontend
npm install                  # 首次
npm run dev                  # http://localhost:5173
```

也可以用脚本（ASCII 内容）：`scripts\start-infra.ps1`、`scripts\dev-backend.ps1`、`scripts\dev-frontend.ps1`。

### 3.3 冒烟验证（复制即用）

```powershell
$base = 'http://localhost:8080/api'

# 登录
$login = Invoke-RestMethod -Uri "$base/auth/login" -Method Post `
  -Body ([Text.Encoding]::UTF8.GetBytes((@{username='student01';password='123456'} | ConvertTo-Json))) `
  -ContentType 'application/json; charset=utf-8'
$token = $login.data.accessToken

# 课程列表
(Invoke-RestMethod -Uri "$base/courses?page=1&size=3" -Headers @{Authorization="Bearer $token"}).data.total  # 期望 8

# 未认证应为 401
try { Invoke-RestMethod -Uri "$base/courses" } catch { $_.Exception.Response.StatusCode.value__ }  # 期望 401
```

> PowerShell 的 `curl.exe -d '{"a":"b"}'` 会丢引号导致 40000；请用 `Invoke-RestMethod` + UTF-8 字节，或把 JSON 写文件再 `--data-binary "@file"`。控制台中文乱码只是编码显示问题，接口实际返回正确的 UTF-8。

### 3.4 演示账号

| 账号 | 密码 | 角色 |
|---|---|---|
| admin | 123456 | ADMIN |
| student01 | 123456 | STUDENT |
| teacher01 / teacher02 | 123456 | TEACHER |

### 3.5 常用地址

| 地址 | 说明 |
|---|---|
| `http://localhost:5173` | 前端 |
| `http://localhost:8080/api` | 后端 Base URL |
| `http://localhost:8080/api/swagger-ui/index.html` | Swagger UI |
| `http://localhost:8080/api/v3/api-docs` | OpenAPI JSON |
| `http://localhost:8080/api/actuator/health` | 健康检查 |
| `http://localhost:8080/api/actuator/prometheus` | 指标 |

---

## 4. 仓库地图

```
D:\TestProject
├── AGENT.md              ← 你正在读的文件
├── README.md             项目介绍与快速开始
├── PROJECT_NOTES.md      本地项目笔记主档（流程/状态/方案索引/提交日志）
├── docker-compose.yml    mysql(3307)/redis(6380)；--profile app 起前后端
├── .env.example          环境变量模板（.env 不入库）
├── .github/workflows/ci.yml
├── docs/
│   ├── 01-技术方案.md    架构、并发、缓存、限流、AI、安全、可观测性
│   ├── 02-数据库设计.md  24 张表、E-R、索引、种子数据
│   ├── 03-接口设计.md    规范、错误码、接口清单与示例
│   ├── 04-分步实施计划.md ★ 开发顺序唯一准绳
│   ├── 05-测试与压测方案.md
│   ├── GITHUB-WORKFLOW.md 前后端协作、Issue 契约与每次提交同步流程
│   ├── plans/            Step 方案（step-N-方案.md；用户确认前不得开发）
│   └── adr/              技术决策记录（0001 单体、0002 Redis Stream、0003 springdoc）
├── scripts/
│   ├── start-infra.ps1 / dev-backend.ps1 / dev-frontend.ps1
│   ├── smoke-step1.ps1   Step 1 端到端验收（真实后端 + DB/Redis）
│   └── github/issue.mjs  Issue 查看/创建/编辑/评论（从 GCM 取 token）
├── backend/
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/main
│       ├── java/com/campus/selection
│       │   ├── common/       Result、ErrorCode、BizException、TraceIdFilter、GlobalExceptionHandler、idempotent
│       │   ├── config/       Security、MybatisPlus、Redis、CORS、OpenAPI
│       │   ├── security/     JwtTokenProvider、JwtAuthenticationFilter、LoginUser、RestSecurityHandler
│       │   └── module/       auth、course、user（后续 auth/selection/term/ai/...）
│       └── resources
│           ├── application.yml / dev / prod
│           ├── db/migration/V1__init_schema.sql、V2__seed_data.sql、V3__add_operation_log_resource.sql
│           ├── mapper/CourseMapper.xml
│           └── scripts/seat_deduct.lua、seat_release.lua、rate_limit.lua
└── frontend/
    ├── package.json、vite.config.ts、tsconfig.json、Dockerfile、nginx.conf
    └── src/{main.ts,App.vue,router,stores,api,layout,views,types,styles}
```

**各模块定位：**

- `common`：全局能力，不放业务
- `security`：JWT 与登录态，不写业务逻辑
- `module/*`：业务模块；模块内固定 `controller/service/mapper/entity/dto/vo`
- `resources/scripts/*.lua`：Redis 原子脚本（Step 4/7 使用）
- `db/migration`：**只增不改**

---

## 5. 技术栈与版本（已锁定）

| 组件 | 版本 | 备注 |
|---|---|---|
| Spring Boot | 3.5.16 | |
| Java | 17 | |
| MyBatis-Plus | 3.5.19 | 另引入 `mybatis-plus-jsqlparser`（分页必需） |
| MySQL | 8.0.33 | 镜像已在本机 |
| Redis | 7 | 镜像已在本机 |
| springdoc-openapi | 2.8.13 | **不要引入 Knife4j**（见 §10） |
| JJWT | 0.12.6 | |
| Flyway | Boot 托管 | |
| Caffeine | Boot 托管 | |
| Vue | 3.5.x | |
| Vite | 6.x | |
| Element Plus | 2.9.x | |
| Pinia | 2.3.x | |
| ECharts | 5.5.x | |
| TypeScript | 5.7.x | |

**新增依赖的规矩**：先在 `docs/01` §3.4 选型表里补一行（用途/理由/备选），再改 `pom.xml` 或 `package.json`；能不加就不加。

---

## 6. 架构铁律

### 6.1 不拆微服务

- 禁止引入 Nacos、Gateway、OpenFeign、Seata、Spring Cloud 任一组件
- 需要异步就用 Redis Stream，需要"配置中心"就用 `sys_config` 表 + 缓存
- 理由见 `docs/adr/0001`；面试时这本身就是加分点

### 6.2 后端分层

```
Controller  只做参数绑定、鉴权、调用 Service、返回 Result
Service     业务编排、事务、缓存、校验
Mapper      数据访问；优先 MyBatis-Plus Wrapper，复杂联表写 XML
Entity      与表一一对应；不出 Controller
DTO/VO      入参/出参；出入参一律用 DTO/VO，不暴露 Entity
```

- 跨模块只能调用对方 Service，禁止跨模块调 Mapper
- 不写"上帝类"；单个 Service 方法 ≤ 80 行，超了拆私有方法/组件
- 纯逻辑（冲突检测、学分计算、先修校验）抽成无状态组件，便于单测

### 6.3 响应与异常

- 成功：`Result.ok(data)`；失败：`throw new BizException(ErrorCode.X)`
- 平白无故不要 `Result.fail`（除了极少数非异常场景），更不要 catch 后吞掉
- 新增错误码：`ErrorCode` 枚举 → `docs/03` §1.4 → 前端映射
- 错误码规则：5 位，`41xxx` 课程、`42xxx` 选课、`43xxx` 限流、`44xxx` AI

### 6.4 数据库

- 表/字段 snake_case；逻辑删除字段 `deleted`；主键 `id`
- 不建物理外键；不写 `SELECT *`（自定义 XML 要列字段）
- 自定义 XML 必须手写 `deleted = 0`（逻辑删除插件不作用于 XML）
- 迁移：只增不改；新脚本 `V3__xxx.sql`；本地验证 `docker compose down -v` 后全量迁移
- 新表必须有中文 COMMENT；关键列必须有 COMMENT

### 6.5 安全

- 学生侧接口一律用 `SecurityUtils.currentUserId()`，不信任请求体里的 userId
- 管理员接口 `@PreAuthorize("hasRole('ADMIN')")`
- 密码只用 BCrypt；日志/响应中禁止出现密码、token
- SQL 只用 `#{}` 参数绑定，禁止 `${}`

### 6.6 日志与追踪

- 日志格式已带 `[traceId]`；新链路不要自己打印 traceId
- 在 Service 中需要关联请求时，用 `MDC.get("traceId")` 或把 `requestId` 显式传入
- 关键业务打 INFO 并带业务标识（如 teachingClassId），异常打 WARN/ERROR

### 6.7 代码风格

- 4 空格缩进（Java），2 空格（TS/Vue）；UTF-8；LF
- Lombok 可用；DTO 用 `@Getter/@Setter` 或用 record（响应对象优先 record）
- 方法命名：`get/create/update/delete/page/list` + 领域名词；布尔值 `isXxx`/`hasXxx`
- 不写"防滥用"的过度抽象；一个 Step 只解决这个 Step 的问题

---

## 7. 开发流程

### 7.0 Step 任务拆分与方案审批（2026-12-22 起强制，先于开发）

> 用户要求“一小步一小步来”：**先细化任务、先出方案、用户确认后才写代码**。完整规则见 `docs/GITHUB-WORKFLOW.md` §0 与 `docs/plans/README.md`。

1. **读**：本文件 §2/§8 → `docs/04` 对应 Step → `docs/01` 相关章节 → `docs/03` 相关接口。
2. **拆任务**：每个任务只负责 **1 个接口** 或 **1~2 个强联动接口**（如“教学班列表 + 详情”）；超过 2 个接口必须再拆。每个任务写清：目标、负责接口、依赖、写入范围、验收、负责人。
3. **写方案**：产出 `docs/plans/step-N-方案.md`（模板见 `docs/plans/README.md`），内容含：目标/范围、任务表、接口契约草案、数据/迁移/错误码、缓存/事务/安全、风险、测试与验收、提交计划。
4. **展示并等待确认**：在对话中向用户展示方案摘要；**用户明确回复同意前**：不写该 Step 业务代码、不创建该 Step 的 `api-doc` Issue、不派发开发任务、不开始下一步。用户有修改意见 → 修订并重新展示。
5. **确认后**：把确认日期、原话摘要、追加约束写入方案与 `PROJECT_NOTES.md`；再创建 Step 的 `api-doc` Issue 与共享任务，开始按任务开发。
6. **开发与提交**：按任务小步推进；每次提交后仍同步 Issue/项目笔记；全部任务完成并通过 Step 验收后，标 `api-ready` 并向用户汇报，等待下一步方案确认。

### 7.1 接手一个 Step 的固定动作（v2）

1. **读**：本文件 §2 与 §8 → `docs/04` 对应 Step → `docs/01` 相关章节 → `docs/03` 相关接口 → `docs/plans/` 是否有已确认方案。
2. **方案 Gate**：按 §7.0 拆任务、写 `docs/plans/step-N-方案.md`、向用户展示并等待确认；未确认前不开发。
3. **确认环境**（方案确认后）：`docker compose up -d`、后端起得来、`/actuator/health` 为 UP。
4. **按任务写代码**：先实体/Mapper → 纯逻辑组件 + 单测 → Service → Controller；每个任务独立验收、小步提交。
5. **自测**：相关单测 → 接口验收（Step 的验收命令/smoke）→ 用 Swagger 点一遍。
6. **收尾**：更新 `docs/03`、`docs/01`（如设计有变）、`docs/04` 勾选、本文件 §2/§8 进度、`PROJECT_NOTES.md`。
7. **提交并推送**：`feat(stepN): ...`，小步提交；提交前 `git status` 检查无构建产物/密钥；`git push origin backend/dev`。
8. **同步 GitHub Issue**：每次提交后更新对应 `api-doc` 契约 Issue、#2 变更日志、#1 项目笔记与 `PROJECT_NOTES.md`（见 §7.4 与 `docs/GITHUB-WORKFLOW.md`）。
9. **交接**：在 §11 变更记录写一行；Step 通过验收后打 `api-ready` 并汇报用户，等待下一步方案的确认。

**不允许**跳过方案确认与验收、不允许"先欠着文档/Issue"、不允许把两个 Step 揉在一起做（除明确并行）。

### 7.4 GitHub Issue 协作（硬性要求）

- **本地项目笔记**：`PROJECT_NOTES.md` 是本地主档；每次提交、方案确认、Step 完成都要更新；GitHub #1 同步摘要 + 提交日志 + 评论。
- **Step 方案**：`docs/plans/step-N-方案.md`；未经用户确认的方案只能算草案，不能据此开发。
- **每次提交后**（不是每个 Step 结束后）都要更新：
  1. 对应 `api-doc` Issue：字段/示例/错误码/行为/验收记录/变更记录；
  2. [#2 接口文档总览](https://github.com/zheng-sijin/campus-course-selection/issues/2)：追加提交变更日志，错误码变化同步表；
  3. [#1 项目笔记](https://github.com/zheng-sijin/campus-course-selection/issues/1)：当前状态 + 提交日志 + 一条评论。
- 每次提交必须 `git push` 到远端分支（后端阶段为 `backend/dev`）；Issue 里记录短 SHA，便于前端对照。
- Issue 的维护用 `scripts/github/issue.mjs`（凭据从 GCM 读取，不要打印/提交 token）：
  ```powershell
  node scripts/github/issue.mjs view 3
  node scripts/github/issue.mjs edit 4 --body-file "$env:TEMP\api-step2.md"
  node scripts/github/issue.mjs comment 1 --body-file "$env:TEMP\commit-note.md"
  ```
- 前端 Agent 接手：只读 `api-ready` 的 `api-doc` Issue 开发（详见 `docs/GITHUB-WORKFLOW.md` §7）。
- 详细流程与示例见 `docs/GITHUB-WORKFLOW.md`。

### 7.2 给 Agent 的入口 Prompt（可直接复用）

```
请按 docs/04-分步实施计划.md 规划 Step N（名称）。
开始前请先阅读：AGENT.md、docs/04 的该 Step、docs/01 的相关章节、docs/03 的相关接口、docs/plans/。
要求：
1. 先不要写代码：把 Step 拆成“每个任务 1~2 个接口”的任务表，产出 docs/plans/step-N-方案.md，向用户展示并等待确认；
2. 用户确认后，严格按已确认方案与 Step 任务清单实现，不越界做后续 Step 的内容；
3. 遵循 AGENT.md §6 的架构铁律（模块化单体、分层、统一异常、错误码同步）；
4. 每个任务完成后跑相关单测/接口验收并小步提交；Step 完成后跑通验收命令，贴出关键输出；
5. 每次提交后同步对应 API Issue、#2、#1 与 PROJECT_NOTES.md；更新 docs/04 勾选与 AGENT.md 进度；
6. 用中文说明：改了什么、怎么验证的、还有什么坑。
```

### 7.3 新增一个接口的 checklist

- [ ] DTO（`@Valid`）+ VO
- [ ] Service 方法（事务/缓存/权限）
- [ ] Controller（`@Tag`、`@Operation`、`@PreAuthorize`、`@Idempotent` 视情况）
- [ ] 错误码（如需）→ `ErrorCode` + `docs/03 §1.4`
- [ ] `docs/03 §2` 接口清单状态更新 + 示例
- [ ] 单测（Service 纯逻辑或 Mock）
- [ ] Swagger 点一遍（`/api/swagger-ui/index.html`）

---

## 8. 进度看板（每次做完一个 Step 更新这里）

| Step | 状态 | 完成日期 | 备注 |
|---|---|---|---|
| 0 | ✅ | 2026-12-22 | 骨架 + 冒烟通过 |
| 1 | ✅ | 2026-12-22 | 113 tests；smoke 85/0；契约 #3 已 `api-ready` |
| 2 | ⬜ | | |
| 3 | ⬜ | | |
| 4 | ⬜ | | |
| 5 | ⬜ | | |
| 6 | ⬜ | | |
| 7 | ⬜ | | |
| 8 | ⬜ | | |
| 9 | ⬜ | | |
| 10 | ⬜ | | |
| 11 | ⬜ | | |
| 12 | ⬜ | | |
| 13 | ⬜ | | |

---

## 9. 文档地图

| 想知道 | 看 |
|---|---|
| 为什么这么设计 | `docs/01-技术方案.md` |
| 表结构/索引/种子数据 | `docs/02-数据库设计.md` |
| 接口/错误码/示例 | `docs/03-接口设计.md` |
| 下一步做什么 | `docs/04-分步实施计划.md` |
| 怎么测/怎么压 | `docs/05-测试与压测方案.md` |
| 为什么不用微服务 / 为什么用 Redis Stream / 为什么不用 Knife4j | `docs/adr/0001~0003` |
| 怎么跑起来、有什么坑 | 本文件 §3、§10 |
| 开发流程、Step 任务拆分与方案审批 | `docs/GITHUB-WORKFLOW.md` §0、本文件 §7.0、`docs/plans/README.md` |
| 当前状态、待确认事项、提交日志 | `PROJECT_NOTES.md`（本地主档）与 GitHub #1 |

---

## 10. 已知坑（踩过，别再踩）

1. **PATH 上的 `java` 是 1.8**，而 `JAVA_HOME` 是 JDK 17。`mvn` 用的是 JAVA_HOME，没问题；但 `java -jar target/xxx.jar` 会报 `UnsupportedClassVersionError`。直接用 `mvn spring-boot:run`，或显式用 `C:\Program Files\Java\jdk-17.0.19+10\bin\java.exe`。
2. **端口冲突**：本机 3306/6379 已被占用，所以本项目固定 3307/6380；改端口要同步 `application.yml`、`docker-compose.yml`、文档。
3. **Knife4j 4.5.0 与 springdoc 2.8 二进制不兼容**（`getGroupConfigs()` 返回类型变了）。已移除 Knife4j，不要加回来；文档用 Swagger UI。
4. **不要用 `@MapperScan` 扫根包**，会把接口误注册为 Mapper。改用每个 Mapper 上的 `@Mapper` 注解。
5. **`JwtAuthenticationFilter` 不能声明为 Spring Bean**，否则会被 Servlet 容器和 Spring Security 各注册一次。当前在 `SecurityConfig` 里 `new`，注入 `StringRedisTemplate` 时同样在配置类内构造。
6. **Flyway 迁移只增不改**。要重置就 `docker compose down -v`（会清空数据）。V2 种子账号密码都是 `123456`，BCrypt 密文已固化在脚本里。
7. **自定义 XML 不套逻辑删除**：`WHERE ... AND deleted = 0` 要手写。
8. **TEXT/JSON 列不写 `DEFAULT NULL`**，MySQL 会报错；已处理。
9. **PowerShell 的 `curl.exe -d` 会吃掉 JSON 引号**，导致 `40000 参数校验失败`；用 `Invoke-RestMethod` 或 `--data-binary "@file"`。控制台中文乱码是显示问题，不要误判为接口问题。
10. **`@Validated` 放在 Controller 上**才能对 `@RequestParam` 的 `@Min/@Max` 生效（`CourseController` 已加）。
11. **测试课程 CS9999 已清理**；如果自己造了测试数据，记得清理或 `down -v` 重置。
12. **前端大包**：Element Plus + ECharts 全量导入导致 chunk 大；已配 `manualChunks`，警告阈值调到 1200。若嫌大，后续可改按需导入（Step 11 可选）。
13. **`StringRedisTemplate` 用于 Lua/计数/幂等**；`RedisTemplate<String,Object>` 带默认类型信息（JSON），不要混用。
14. **幂等注解不强制**：请求未带 `X-Request-Id` 时直接放行；核心选课最终靠数据库唯一索引兜底。
15. **`@EnableCaching` + Caffeine**：`CourseService.detail` 目前是 L1 缓存；Step 6 会替换成两级缓存，注意清掉旧注解避免双重缓存。
16. **CI 里 `npm ci` 需要 `package-lock.json`**：已在仓库中，不要删。
17. **`mvn test` 目前有 113 个单测**（Step 1 后），仍无 Spring 上下文/真实 DB 集成测试；要加集成测试请用 Testcontainers，否则会因连不上 DB/Redis 失败；端到端用 `scripts/smoke-step1.ps1`（需要后端已启动）。
18. **Spring Boot 3.5.16 与 springdoc 2.8.13** 已验证可用；升级前先看 `docs/adr/0003`。
19. **GitHub Issue 维护**：使用 `scripts/github/issue.mjs`（凭据来自 GCM）；不要把 token 写进命令历史、Issue 或仓库；每次提交后都要同步 Issue，否则前端契约会失真。
20. **PowerShell 5.1 的 JSON 陷阱**：不要用 `Get-Content -Raw | ConvertTo-Json` 直接拼 Issue 正文（中文/大正文容易出错）；写 UTF-8 markdown 文件，用 `scripts/github/issue.mjs --body-file` 上传。
21. **Windows PowerShell 5.1 空 POST 会带 `application/x-www-form-urlencoded`**：`POST /auth/logout` 的 `@RequestBody(required=false)` 仍可能先报 415；`AuthController` 内仅对 `/auth/logout` 空体用 `@ExceptionHandler(HttpMediaTypeNotSupportedException)` 兼容（路径守卫；登录/刷新带错 Content-Type 返回 40000）。该 handler 内必须自行 `try/catch` 转统一 `Result`（`@ExceptionHandler` 方法里再抛异常不会走 GlobalExceptionHandler，会变 HTTP 500）；`contentLength != 0` 视为可能非空。不要删除或扩大该兼容；`GlobalExceptionHandler` 也已兜底 `HttpMediaTypeNotSupportedException` → 40000。
22. **登录锁定 Redis key 归一化**：`auth:fail:{username}` / `auth:lock:{username}` 使用 trim + lowercase；排查/清理时用归一化后的 key；`auth:lock` TTL 900s、`auth:fail` 首次失败起 300s。测试中清锁：`docker exec cs-redis redis-cli DEL auth:fail:student01 auth:lock:student01`。
23. **操作日志切面顺序**：`@Idempotent`（`@Order(1)`）在 `@OperationLog`（`@Order(2)`）外层，幂等重复请求不写操作日志；被 `@PreAuthorize` 拒绝的写请求会记录 `success=0`；`sys_operation_log.resource` 由 V3 迁移新增；`request_body` 超过 4000 字符截断并递归脱敏（子串匹配 password/passwd/pwd/token/secret/credential/authorization）。
24. **`spring.jackson.date-format` 对 `LocalDateTime` 不生效**：`UserVO` 的时间字段已加 `@JsonFormat(pattern="yyyy-MM-dd HH:mm:ss")`；既有 `CourseVO` 等仍可能输出 ISO 格式，Step 2/后续统一处理时注意。
25. **认证依赖 Redis**：登录（refresh 存储 + 失败锁定）、刷新、登出依赖 Redis；Redis 不可用时可能 50000；黑名单校验在 Redis 异常时 fail-open。`LoginLogService` / `OperationLogService` 使用 `REQUIRES_NEW` 独立事务，落库失败只 WARN，不影响业务响应。
26. **输入严格性**：`PUT /users/{id}/status` 的 `status` 用自定义 Jackson 反序列化，只接受整型 0/1（`"0"`、`1.5` 等 → 40000，避免误禁用）；登录 `username` 查库前 trim；创建用户 `roles` 编码 trim+大写归一（与筛选一致）；登录/刷新 `roles` 按角色 id 排序。改这些字段/反序列化时，同步 `UserStatusJsonTest`、`AuthControllerWebTest`、`smoke-step1.ps1`。

---

## 11. 变更记录

| 日期 | 变更 | 负责人 |
|---|---|---|
| 2026-12-22 | 初始骨架：后端/前端/数据库/文档/部署/CI/ADR | 初始搭建 |
| 2026-12-22 | 建立 GitHub 仓库、`backend/dev` 分支与 Issue 协作工作流；新增 `docs/GITHUB-WORKFLOW.md`、`scripts/github/issue.mjs`；Step 1 契约 Issue #3 | Lead |
| 2026-12-22 | Step 1 认证与权限闭环：refresh/logout/锁定/黑名单/登录日志/操作日志/菜单/用户管理/角色；新增 V3 迁移与 `scripts/smoke-step1.ps1`；113 tests、smoke 85/0 | Lead + backend-auth + backend-user + reviewer |
| 2026-12-22 | 开发流程 v2：Step 拆成 1~2 接口的小任务、方案先经用户确认再开发；新增 `PROJECT_NOTES.md`、`docs/plans/README.md`；暂停 Step 2 开发等待确认 | Lead |
| | | |

---

## 12. 待办与下一步

**当前状态：已暂停，等待用户确认流程**

- Step 1 已完成（`b3ff7bf`，113 tests、smoke 85/0，#3 `api-ready`）
- **Step 2 尚未开始**：未写代码、未创建 Step 2 `api-doc` Issue、未派发开发任务
- 下一步：用户确认流程后，Lead 先提交 `docs/plans/step-2-方案.md`（任务拆分 + 接口契约草案 + 验收计划），**经用户确认后**再创建 Step 2 契约 Issue 与任务并开发

**Step 2 范围预告**（`docs/04` Step 2）：学院/专业、学期/当前学期、先修关系（自环/成环校验）、教学班分页/详情/创建/修改、上课时间整班覆盖；错误码 41101–41106；字典缓存；`selectByIdForUpdate` 与 Step 4 预热占位。

**后续：** Step 2 → 3 → 4 → 5（并发主线）→ 6/7/8（性能与可观测）→ 9/10（AI/候补）→ 11（前端）→ 12（测试压测）→ 13（交付）

**如果要砍功能：** 先砍 Step 10（候补）、Step 9 降级为纯规则、Step 8 的 Grafana 面板降为 Prometheus 指标；**并发主线（3/4/5）与工程化（12/13）不能砍**。

---

## 13. 禁止事项

- ❌ 引入微服务相关组件
- ❌ 引入 Knife4j（版本不兼容）
- ❌ 在代码里写死密钥/密码/API Key
- ❌ 修改已执行过的 Flyway 脚本
- ❌ 跳过验收或文档直接进入下一步
- ❌ 用 `SELECT *`、`${}` 拼接 SQL
- ❌ 把 `Entity` 直接作为接口入参/出参
- ❌ 为了"看起来高级"而堆框架（Netty、Seata、ES 等，除非有 ADR 说明）
- ❌ 提交构建产物（`target/`、`node_modules/`、`dist/`）或 `.env`
- ❌ 在 `main` 直接开发（后端阶段用 `backend/dev`，前端阶段用 `frontend/dev`）
- ❌ 提交后不同步 GitHub Issue（接口文档 / 项目笔记）；前端只能按 `api-ready` 契约开发
- ❌ 未经用户明确确认 `docs/plans/step-N-方案.md` 就开始写该 Step 代码 / 创建该 Step 契约 Issue / 派发开发任务
- ❌ 跳过 `PROJECT_NOTES.md` 与 #1 的同步；或把“方案草案”当成已确认方案
- ❌ 打印或提交 GitHub token、密码、私钥
