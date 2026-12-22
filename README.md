# 校园课程抢选平台

> **SpringBoot 3 + Vue 3 + MySQL 8 + Redis 7** 的高并发选课系统
> 本科毕业设计 / 求职项目 · 模块化单体 · 不拆微服务
>
> GitHub 仓库：https://github.com/zheng-sijin/campus-course-selection
> 接口契约：[接口文档总览](https://github.com/zheng-sijin/campus-course-selection/issues/2) · 项目笔记：[接手须知与开发日志](https://github.com/zheng-sijin/campus-course-selection/issues/1)
> 本地项目笔记：[PROJECT_NOTES.md](./PROJECT_NOTES.md) · 开发流程：[docs/GITHUB-WORKFLOW.md](./docs/GITHUB-WORKFLOW.md)

[![CI](.github/workflows/ci.yml/badge.svg)](.github/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-17-orange)
![SpringBoot](https://img.shields.io/badge/SpringBoot-3.5.16-green)
![Vue](https://img.shields.io/badge/Vue-3.5-42b883)
![License](https://img.shields.io/badge/license-MIT-lightgrey)

---

## 它解决什么问题

高校选课开放瞬间，热门教学班被瞬时打爆；而选课不是"扣库存"那么简单——它要同时满足**时间冲突、学分上限、先修课、同课多班互斥**四类约束。

本项目在 2000 并发下保证：

- **0 超卖**（Redis + Lua 预扣 + DB CHECK 兜底 + 对账）
- **0 约束违规**（事务内校验 + 唯一索引）
- 选课接口 **P99 < 200ms**（预扣 + 入队路径）

技术主线：**Redis 预扣 → Redis Stream 削峰 → 消费端幂等落库 → 对账补偿**，外加 JWT + RBAC、Caffeine/Redis 两级缓存、令牌桶限流、Prometheus 可观测性、LLM 选课顾问。

> 与"秒杀系统的区别"、"为什么不用微服务"、"为什么用 Redis Stream 而不是 RocketMQ"，见 `docs/01-技术方案.md` 与 `docs/adr/`。

---

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Spring Boot 3.5.16、Spring Security + JWT、MyBatis-Plus 3.5.19、Flyway、Actuator/Prometheus |
| 数据 | MySQL 8.0.33、Redis 7（缓存 / 预扣 / 幂等 / Stream） |
| 前端 | Vue 3.5、Vite 6、TypeScript、Element Plus、Pinia、ECharts |
| 部署 | Docker Compose、Nginx、GitHub Actions |

完整选型与理由：`docs/01-技术方案.md` §3.4。

---

## 快速开始

### 0. 前置

JDK 17（`JAVA_HOME`）、Maven 3.9+、Node 22、Docker。

> 本机 PATH 上的 `java` 可能是 1.8，`mvn` 会用 `JAVA_HOME`（17）；请不要直接 `java -jar`，除非确认是 JDK 17。

### 1. 启动依赖

```powershell
docker compose up -d          # MySQL 3307 + Redis 6380
```

### 2. 启动后端

```powershell
cd backend
mvn -B -ntp spring-boot:run   # Flyway 自动建表 + 种子数据，监听 8080，前缀 /api
```

### 3. 启动前端

```powershell
cd frontend
npm install
npm run dev                   # 5173，代理 /api -> 8080
```

### 4. 打开

| 地址 | 说明 |
|---|---|
| http://localhost:5173 | 前端 |
| http://localhost:8080/api/swagger-ui/index.html | 接口文档 |
| http://localhost:8080/api/actuator/health | 健康检查 |

### 5. 登录

| 账号 | 密码 | 角色 |
|---|---|---|
| `student01` | `123456` | 学生 |
| `teacher01` | `123456` | 教师 |
| `admin` | `123456` | 管理员 |

---

## 目录结构

```
.
├── AGENT.md                 ★ Agent / 开发者接手说明（先读它）
├── PROJECT_NOTES.md          本地项目笔记主档（流程/状态/方案/提交日志）
├── docs/                    方案、数据库、接口、分步计划、测试、ADR、协作流程
├── backend/                 Spring Boot 3 后端
├── frontend/                Vue 3 前端
├── docker-compose.yml       依赖与应用编排
├── scripts/                 本地启动脚本；github/issue.mjs 维护 Issue
└── .github/workflows/ci.yml CI
```

---

## 协作与接口契约（前后端分离）

本项目采用**后端先行、Issue 驱动契约**的协作方式：

- **先方案、后开发**：每个 Step 先拆成“每个任务 1~2 个接口”的任务表，产出 `docs/plans/step-N-方案.md`，**经用户确认后**才写代码；未确认前不开发；
- 后端在 `backend/dev` 开发；每次提交后同步更新 GitHub 的接口文档 Issue 与项目笔记 Issue；
- 后端完成后，前端 Agent 阅读带 `api-ready` 标签的 `api-doc` Issue，在 `frontend/dev` 开发；
- `main` 为集成分支。

开始前请阅读：

- [AGENT.md](./AGENT.md)：工程规范、当前进度、已知坑
- [docs/GITHUB-WORKFLOW.md](./docs/GITHUB-WORKFLOW.md)：分支、Issue 维护、每次提交的固定动作
- [PROJECT_NOTES.md](./PROJECT_NOTES.md)：本地项目笔记主档（流程、待确认、步骤方案索引、提交日志）
- [docs/plans/README.md](./docs/plans/README.md)：Step 任务拆分与方案模板（开发前必须经用户确认）
- GitHub Issues：[项目笔记 #1](https://github.com/zheng-sijin/campus-course-selection/issues/1) · [接口文档总览 #2](https://github.com/zheng-sijin/campus-course-selection/issues/2) · [Step 1 契约 #3](https://github.com/zheng-sijin/campus-course-selection/issues/3)

---

## 文档

| 文档 | 内容 |
|---|---|
| [AGENT.md](./AGENT.md) | 接手说明、当前进度、已知坑、开发流程 |
| [docs/01-技术方案.md](./docs/01-技术方案.md) | 架构、并发控制、缓存、限流、AI、安全、可观测性 |
| [docs/02-数据库设计.md](./docs/02-数据库设计.md) | 24 张表、E-R、索引、种子数据 |
| [docs/03-接口设计.md](./docs/03-接口设计.md) | 统一响应、错误码、接口清单与示例 |
| [docs/04-分步实施计划.md](./docs/04-分步实施计划.md) | Step 0~13 的实施顺序与验收标准 |
| [docs/05-测试与压测方案.md](./docs/05-测试与压测方案.md) | 测试分层、JMeter 场景、故障演练 |
| [docs/GITHUB-WORKFLOW.md](./docs/GITHUB-WORKFLOW.md) | 前后端分离协作、Issue 契约与每次提交同步流程 |
| [PROJECT_NOTES.md](./PROJECT_NOTES.md) | 本地项目笔记主档：流程、当前状态、待确认、提交日志 |
| [docs/plans/](./docs/plans/README.md) | Step 任务拆分与开发方案（用户确认后才开发） |
| [docs/adr/](./docs/adr/) | 架构决策记录 |

---

## 当前状态

**Step 0（骨架）已完成**；**Step 1（认证与权限闭环）已完成**；**当前已暂停**，下一步 Step 2（基础数据与教学班管理）需先提交任务拆分与开发方案，经用户确认后再开发。

Step 1 已交付：

- refresh token 轮换、登出黑名单、登录失败锁定（40102）、登录日志、操作日志（脱敏）、动态菜单、用户管理、角色列表；
- 前端对接契约：[Step 1 接口契约 #3](https://github.com/zheng-sijin/campus-course-selection/issues/3)（已 `api-ready`）；
- 验收：`mvn test` 113 tests、`scripts/smoke-step1.ps1` 85/0、Flyway V1–V3。

当前协作基线：

- GitHub 仓库已建立，`main` / `backend/dev` 已推送；
- 项目笔记、接口文档总览、Step 1 契约已建立并置顶（#3 已 `api-ready`）；
- 开发流程 v2：每个 Step 先拆任务、先出方案，用户确认后再开发（见 `PROJECT_NOTES.md`、`docs/plans/`）；
- 每次提交必须同步 Issue（见 [docs/GITHUB-WORKFLOW.md](./docs/GITHUB-WORKFLOW.md)）；
- 后端完成后由前端 Agent 阅读 `api-ready` 的接口 Issue，在 `frontend/dev` 开发。

骨架已包含：

- 可运行的前后端 + Flyway 24 张表 + 种子数据
- 登录/课程查询/新增课程/幂等/权限 的完整链路
- 统一响应、错误码、全局异常、traceId
- Swagger 文档、Prometheus 指标、Docker/CI/文档

开发进度与下一步见 [AGENT.md](./AGENT.md) §2、§8。

---

## 常用命令

```powershell
# 后端
cd backend
mvn -B -ntp test              # 单测
mvn -B -ntp -DskipTests package

# 前端
cd frontend
npm run build                 # 类型检查 + 构建
npm run type-check

# 重置数据库（清空全部数据）
docker compose down -v
docker compose up -d

# 全栈容器
docker compose --profile app up -d --build
```

---

## 说明

- 端口使用 3307 / 6380，避免与本机已有的 MySQL / Redis 冲突
- 不引入 Knife4j（与 springdoc 2.8 不兼容），接口文档使用 Swagger UI
- 不拆微服务（理由见 `docs/adr/0001`）

## License

MIT
