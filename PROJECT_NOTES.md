# 项目笔记（本地主档）

> 本文件位于项目根目录，是本地项目笔记的主档；GitHub [#1 项目笔记](https://github.com/zheng-sijin/campus-course-selection/issues/1) 为跨 Agent 的同步看板。
> 每次提交、每个 Step 开始/完成、每次方案确认，都必须同步本文件 + #1 + 对应接口 Issue。
> 最后更新：2026-12-22（开发流程 v2：Step 任务拆分 + 方案审批；**暂停等待用户确认**）

| 项 | 值 |
|---|---|
| 仓库 | https://github.com/zheng-sijin/campus-course-selection |
| 本地 | `D:\TestProject` |
| 分支 | `main`（集成）、`backend/dev`（后端开发，当前）、`frontend/dev`（后端完成后） |
| 当前阶段 | Step 0、Step 1 已完成；**Step 2 尚未开始**（等待用户确认开发流程 + 审阅 Step 2 方案） |
| 共享看板 | [#1 项目笔记](https://github.com/zheng-sijin/campus-course-selection/issues/1) · [#2 接口总览](https://github.com/zheng-sijin/campus-course-selection/issues/2) · [#3 Step 1 契约](https://github.com/zheng-sijin/campus-course-selection/issues/3) |
| 流程手册 | [docs/GITHUB-WORKFLOW.md](./docs/GITHUB-WORKFLOW.md) · [docs/plans/README.md](./docs/plans/README.md) |
| 工程规范 | [AGENT.md](./AGENT.md) |

---

## 0. 当前状态（先看这里）

- **已暂停**：用户要求“一小步一小步来”，每个 Step 先拆任务、先出方案，**用户确认方案后才开发代码**。
- **Step 1 已完成**：提交 `b3ff7bf`，`mvn test` 113 tests、`smoke-step1.ps1` 85/0；#3 已 `api-ready`。
- **Step 2 尚未开始**：没有 Step 2 代码、没有创建 Step 2 的 `api-doc` Issue、没有创建 Step 2 开发任务。
- **下一步动作**：待用户确认本流程后，Lead 先提交 **Step 2 任务拆分 + 开发方案**（`docs/plans/step-2-方案.md`），经用户确认后才创建 Step 2 契约 Issue 并开发。
- **当前无需开发动作**；本文件与流程手册的变更提交仅用于记录流程，不改业务代码。

> 注：工作区存在未跟踪的 `开题报告/`（用户资料，含 docx/pdf、`_build`、`~$...docx` 临时锁文件），未纳入提交；是否入库待用户确认。

---

## 1. 开发流程 v2（2026-12-22 起生效，强制）

> 目标：把“大 Step 一次性做完”改成“**先方案、后开发；小任务、可验收；每步可回滚/可讨论**”。

### 1.1 每个 Step 的固定节奏

```
读文档 → Step 拆分任务 → 写方案 → 用户确认 → 创建/更新契约 Issue 与任务 → 逐任务开发/自测/Review → 更新文档与 Issue → Step 验收 → 汇报并等待下一步
```

### 1.2 任务拆分规则

1. **先拆任务，后写代码**：Lead 先读 `docs/04` 对应 Step、`docs/01/02/03` 和现有代码，把 Step 拆成若干可独立验收的任务。
2. **任务粒度**：每个任务只负责 **1 个接口**，或 **1~2 个强联动接口**（例如“教学班列表 + 详情”）；超过 2 个接口或跨度过大的任务必须继续拆分。
3. 每个任务必须写清：
   - 任务目标与对应需求条目；
   - 负责的接口（方法 + 路径，1~2 个）；
   - 数据/迁移、错误码、鉴权、缓存/事务等约束；
   - 验收方式（单测 + 接口验证/DB 校验）；
   - 写入范围（文件/目录）与依赖；
   - 负责人/Agent（Lead 或 teammate）。
4. 任务写成 `docs/plans/step-N-方案.md` 的任务表，并同步到共享任务板（`team_task_*`）与项目笔记。

### 1.3 方案审批 Gate（硬性）

- **开发前**：Lead 在对话中向用户展示本 Step 的：
  1. 目标与范围（明确不做什么）；
  2. 任务拆分表（任务、接口、依赖、验收）；
  3. 接口契约草案（字段/错误码/HTTP 语义/示例）；
  4. 数据与迁移、缓存/事务/安全等设计要点；
  5. 风险与待确认问题；
  6. 预计验证方式与提交计划。
- **用户明确回复“可以/按此开发”之前**：
  - ❌ 不写该 Step 的业务代码；
  - ❌ 不创建该 Step 的 `api-doc` 契约 Issue（方案可先以 `docs/plans/step-N-方案.md` 存在，供讨论）；
  - ❌ 不把任务标为可执行、不派发开发任务；
  - ❌ 不开始下一步。
- 用户提出修改 → 修订方案并重新展示，直到确认。
- 确认后，记录“用户确认日期 + 最终方案版本”，再进入开发。

### 1.4 开发与提交

- 按任务推进；任务间有依赖时按依赖顺序；文件范围不重叠时可由多个 Agent 并行。
- 每个任务完成后：跑相关单测/接口验收 → 自查/Review → 更新本地文档 → **提交并推送** → 同步 GitHub Issue。
- **每次提交后**仍按原要求同步：
  - 对应 Step 的 `api-doc` Issue（字段/错误码/行为/验收/变更记录）——无接口变化时也要在 Issue 变更记录注明“无接口变化”；
  - [#2 接口总览](https://github.com/zheng-sijin/campus-course-selection/issues/2) 的提交变更日志；
  - 本文件 + [#1 项目笔记](https://github.com/zheng-sijin/campus-course-selection/issues/1) 的当前状态、提交日志、评论。
- 文档滞后于代码的提交视为未完成。

### 1.5 Step 完成与下一步

- 一个 Step 全部任务完成后，跑该 Step 的完整验收（单测 + 真实接口 smoke/DB 检查），更新：
  - `docs/03`（接口/错误码）、`docs/04`（勾选/验收记录）、`AGENT.md`（进度/坑）、`README.md`（如需要）、本文件；
  - Step 的 `api-doc` Issue → 打 `api-ready`；
  - #1/#2 状态与提交日志。
- 向用户汇报：改了什么、怎么验证、遗留/风险、下一步建议；**下一步方案仍需用户确认**后再开发。
- 前端阶段同样适用：先给前端任务拆分/方案，用户确认后，前端 Agent 读取 `api-ready` Issue 在 `frontend/dev` 开发。

### 1.6 项目笔记维护

- 本文件 `PROJECT_NOTES.md`：本地主档，记录流程、当前状态、待确认事项、Step 任务/方案索引、提交日志、已知限制。
- GitHub #1：跨 Agent 同步看板；每次提交同步当前状态 + 提交日志 + 评论。
- `docs/plans/step-N-方案.md`：每个 Step 的拆解与方案（审批前为草案；审批后冻结为“已确认版本”，后续变更需记录）。
- `docs/GITHUB-WORKFLOW.md`：流程手册；`AGENT.md`：工程接手与已知坑；`docs/04`：开发顺序唯一准绳。
- 冲突处理：以代码 + 本文件最新记录为准，立即修正 Issue 与文档。

---

## 2. 项目概况与环境

- **项目**：校园课程抢选平台（SpringBoot 3.5.16 + Vue 3 + MySQL 8 + Redis 7；模块化单体）。
- **目标**：高并发选课、0 超卖、约束校验、缓存/限流/可观测、AI 顾问、候补。
- **本地依赖**：MySQL 3307 / Redis 6380（`docker compose up -d`）；JDK 17、Maven 3.9.9、Node 22、Docker。
- **启动**：`cd backend; mvn -B -ntp spring-boot:run`（8080，前缀 `/api`）。
- 完整工程规范、已知坑见 [AGENT.md](./AGENT.md) §3、§6、§10。

---

## 3. 已完成内容

### Step 0 — 项目骨架（2026-12-22）

- 提交 `6074a00`（main）；前后端骨架、Flyway V1/V2（24 表 + 种子）、统一响应/异常/traceId、JWT 登录、课程列表/详情/新增、Swagger、Docker/CI/文档。
- 验收：`mvn test` 3 passed、`npm run build`、登录/课程/健康检查（见 `docs/04` Step 0）。

### Step 1 — 认证与权限闭环（2026-12-22 完成）

- 提交 [`b3ff7bf`](https://github.com/zheng-sijin/campus-course-selection/commit/b3ff7bf)（`backend/dev`）。
- 交付：refresh token 轮换、登出黑名单 + 可选 refresh 吊销、登录失败锁定、登录日志、操作日志（脱敏）、动态菜单、用户分页/创建/启禁用、角色列表；V3 迁移 `sys_operation_log.resource`；`scripts/smoke-step1.ps1`。
- 验收：`mvn -B -ntp test` **113 tests / 0 failures**；`smoke-step1.ps1` **85 passed / 0 failed**；Flyway V1–V3；独立 Review 无阻断（M1/M2 已修复并补测）。
- 契约：[#3 接口契约 · Step 1](https://github.com/zheng-sijin/campus-course-selection/issues/3) 已 `api-ready`。
- 验收后状态：DB `sys_user`=4、`course`=8，无 smoke 残留；保留审计日志；Redis 测试键已清理；后端已停止。
- 关键文件：`module/auth/**`、`module/user/**`、`common/audit/**`、`common/web/ClientInfo.java`、`security/**`、`docs/03 §3.8`、`docs/04 Step 1`。

### 流程与协作基础设施

- 提交 `786bb6b`：`docs/GITHUB-WORKFLOW.md`、`scripts/github/issue.mjs`、Issue 看板与分支策略。
- GitHub：#1 项目笔记、#2 接口总览、#3 Step 1 契约；#1/#2 置顶；#3 `api-ready`。
- 凭据：SSH 身份 `zheng-sijin`（指纹匹配）；GCM 已存 GitHub API token（不落库）；Issue 维护走 `scripts/github/issue.mjs`。

---

## 4. 提交日志（最新在上）

| 日期 | Commit | 分支 | 内容 | 验证/备注 |
|---|---|---|---|---|
| 2026-12-22 | 本次流程记录提交（见 `git log`） | `backend/dev` | 新增 `PROJECT_NOTES.md`、`docs/plans/README.md`；流程 v2（Step 任务拆分 + 方案审批）；同步 AGENT/README/WORKFLOW/docs/04 与 Issue | 仅文档/流程；无业务代码；Step 2 仍未开始 |
| 2026-12-22 | `b3ff7bf` | `backend/dev` | Step 1 认证与权限闭环（含 V3 迁移、smoke 脚本、Review 修复） | 113 tests；smoke 85/0；#3 `api-ready` |
| 2026-12-22 | `786bb6b` | `backend/dev` | Issue 协作工作流、文档与 `issue.mjs` | 创建/置顶/编辑/评论验证 |
| 2026-12-22 | `6074a00` | `main` | Step 0 基线 | 冒烟通过 |

---

## 5. 待办与待确认

### 待用户确认
- [ ] **开发流程 v2** 是否符合预期（Step 拆分 → 方案 → 用户确认 → 开发 → 验收/文档/Issue）？
- [ ] `开题报告/` 是否纳入仓库（建议先关闭 Word，排除 `~$*` 临时文件与 `_build`）。
- [ ] 确认后：Lead 提交 **Step 2 任务拆分 + 开发方案** 供审阅；批准后才开发。

### Step 2 预告（尚未开始，仅范围，不是已批准方案）
- 范围（`docs/04` Step 2）：学院/专业、学期与当前学期、先修关系（自环/成环校验）、教学班分页/详情/创建/修改、上课时间整班覆盖；错误码 41101–41106；字典缓存与写后失效；`selectByIdForUpdate` 与 Step 4 预热占位。
- 任务拆分与接口契约将在 `docs/plans/step-2-方案.md` 给出，等待确认。

### 后续
- Step 2 → Step 10 后端（每个 Step 先方案后开发）；前端阶段（`frontend/dev`）在后端完成后按 `api-ready` Issue 开发；最终合入 `main`。

---

## 6. 已知限制与风险（Step 1 遗留，已记录在 #3）

- 禁用/刷新不吊销旧 access token；禁用不删 refresh key；角色变更对新 access 权限延迟生效。
- refresh 50000 可能已消费旧 token；登出无体/空 form 兼容依赖 `AuthController` 路径守卫（不要扩大）。
- `keyword` 的 `%`/`_` 按 LIKE 通配符；非管理员非法请求体参数校验 40000 优先于 40300。
- `status` 严格整型 0/1；用户名 trim；roles trim+大写归一；登录/刷新 roles 按 id 排序。
- `开题报告/` 未跟踪；生产必须设置 `JWT_SECRET`（开发默认值不可用于生产）。
