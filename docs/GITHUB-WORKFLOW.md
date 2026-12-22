# GitHub 协作与 Issue 维护流程

> 本文是前后端分离开发、Issue 驱动接口契约的操作手册。
> 配套共享看板：[项目笔记 #1](https://github.com/zheng-sijin/campus-course-selection/issues/1) · [接口文档总览 #2](https://github.com/zheng-sijin/campus-course-selection/issues/2) · [Step 1 契约 #3](https://github.com/zheng-sijin/campus-course-selection/issues/3)
> 本地主档：[PROJECT_NOTES.md](../PROJECT_NOTES.md) · Step 方案：[docs/plans/README.md](./plans/README.md)

---

## 0. Step 任务拆分与方案审批（2026-12-22 新增，强制先于开发）

> 规则来源：用户要求“先细化步骤，把每个 Step 拆成多个任务，每个任务 1~2 个接口；开发前先展示本 Step 方案，确认后再开发；代码完成后维护文档和 Issue，并在项目目录维护项目笔记”。

### 0.1 每个 Step 的顺序

```
读文档 → 拆分任务 → 写 docs/plans/step-N-方案.md → 向用户展示方案 → 等待确认
   → 确认后：创建 Step 契约 Issue + 共享任务 → 逐任务开发/测试/Review
   → 每次提交同步文档与 Issue → Step 验收（api-ready）→ 汇报 → 下一步方案
```

### 0.2 任务拆分

- 每个任务只负责 **1 个接口**，或 **1~2 个强联动接口**（例如“教学班列表 + 详情”）；超过 2 个接口必须再拆。
- 每个任务写清：目标、负责接口（方法+路径）、依赖、写入范围、验收方式、负责人。
- 方案写入 `docs/plans/step-N-方案.md`；模板见 [docs/plans/README.md](./plans/README.md)。

### 0.3 方案审批 Gate

- 开发前，Lead 在对话中向用户展示：本 Step 目标/范围、任务拆分表、接口契约草案、数据/迁移/错误码、风险与验收方式。
- **用户明确确认前**：不写该 Step 业务代码、不创建该 Step 的 `api-doc` Issue、不派发开发任务、不开始下一步。
- 用户要求修改 → 修订方案并重新展示；确认后记录日期、原话摘要、追加约束。
- 确认后，才创建 Step 的 `api-doc` Issue、共享任务并开始开发。

### 0.4 项目笔记

- 本地主档：[PROJECT_NOTES.md](../PROJECT_NOTES.md)，记录流程、当前状态、待确认、任务/方案索引、提交日志与限制。
- GitHub 看板：#1（同步摘要 + 提交日志 + 评论）；接口契约：#2 与各 Step 的 `api-doc` Issue。
- **每次提交仍须同步**：本 Step 的 API Issue（无接口变化也要在变更记录注明）、#2 提交变更日志、#1 与 `PROJECT_NOTES.md`。

---

## 1. 为什么要维护 Issue

本项目采用**前后端分离、后端先行**：

1. 后端在 `backend/dev` 开发，代码与接口实现同步推进；
2. 每次提交后，把接口契约写入 GitHub 的 `api-doc` Issue，把进度与决策写入项目笔记 Issue；
3. 后端完成后，前端 Agent **只读 Issue 契约**即可在 `frontend/dev` 独立开发，不需要猜后端实现；
4. 项目笔记是跨 Agent 的共享交接板：接手时先读 #1，再看 #2 和各 `api-doc` Issue。

**硬性要求：Step 方案须经用户确认后才能开发；每次提交后都必须更新 Issue 与项目笔记，不允许“先欠着”。**

---

## 2. 仓库与分支

- 仓库：https://github.com/zheng-sijin/campus-course-selection
- 本地：`D:\TestProject`
- 远程：`origin` = `git@github.com:zheng-sijin/campus-course-selection.git`（SSH）
- 分支：
  - `main`：集成分支，只放已验证代码；
  - `backend/dev`：后端开发（当前）；
  - `frontend/dev`：前端开发（后端完成后从 `main` 切出）；
  - 特性分支可选：`feat/backend-step1` 等，但每个 Step 的提交最终必须进入 `backend/dev` 并推送。

---

## 3. Issue 地图与标签

| Issue | 用途 |
|---|---|
| [#1 项目笔记 · 接手须知与开发日志](https://github.com/zheng-sijin/campus-course-selection/issues/1) | 跨 Agent 共享看板：当前状态、最新提交、环境、提交日志、交接清单 |
| [#2 接口文档 · 总览与索引](https://github.com/zheng-sijin/campus-course-selection/issues/2) | 通用约定、HTTP 语义、错误码总表、各模块索引、**提交变更日志** |
| [#3 Step 1 认证与权限闭环](https://github.com/zheng-sijin/campus-course-selection/issues/3) | Step 1 接口契约、示例、错误码、已知限制、前端对接要点 |
| 后续 Step | 每个 Step / 模块按需创建 `api-doc` Issue；由 #2 索引链接 |

标签：

| 标签 | 含义 |
|---|---|
| `api-doc` | 接口契约文档（不是“可对接”标记） |
| `api-ready` | 接口已实现 + 验收通过 + 文档定稿，**前端可开始对接** |
| `project-notes` | 项目笔记 / 交接 |
| `backend` / `frontend` | 所属端 |
| `step-1` … | 对应 `docs/04` Step |
| `handoff` | 需要另一方接手/关注 |

> 前端只对接带 `api-ready` 的 `api-doc` Issue；未打完的 Issue 字段仍可能变化。

---

## 4. 每次提交的固定流程

### 4.1 提交前（本地）

1. 完成本 Step 任务，跑通验收命令和单元测试：
   ```powershell
   cd D:\TestProject\backend
   mvn -B -ntp test
   mvn -B -ntp -DskipTests package
   ```
2. 更新本地文档：`docs/03`（接口/错误码）、`docs/04`（勾选）、`AGENT.md`（进度/变更记录）、本 Issue 对应内容；
3. 检查无构建产物/临时文件/密钥：
   ```powershell
   git status --short
   git diff --stat
   ```
4. 提交并推送：
   ```powershell
   # 只加入本次要提交的文件；不要盲目 git add -A（工作区可能有别人的未跟踪文件）
   git add <path1> <path2> ...
   git commit -m "feat(step1): ..."
   git push origin backend/dev
   ```
   提交信息：`feat(stepN): ...` / `test(stepN): ...` / `docs(stepN): ...` / `chore(...)`。

> 先 push 再更新 Issue：这样 Issue 中的 Commit 链接/短 SHA 与远端一致；推送失败就不要更新 Issue。

### 4.2 提交后（GitHub，必须）

取短 SHA：

```powershell
git rev-parse --short HEAD
```

1. **更新对应 `api-doc` Issue**（有接口/错误码/行为变化时）：
   - 用 `scripts/github/issue.mjs` 的 `edit` 更新正文（保持“最后更新”、实现状态、验收记录、变更记录最新）；
   - 在 Issue 底部「变更记录」追加：日期、Commit、分支、变更摘要；
   - 若契约完成，标题/状态改为 ✅，并添加 `api-ready` 标签（`edit --labels ...` 会整体替换标签，注意保留原有标签）。
2. **更新 #2 总览**：
   - 在「§5 提交变更日志」表格追加一行（日期、Commit、分支、摘要、详情链接）；
   - 若错误码变化，同步 §2.3 错误码表；若接口索引状态变化，同步 §1。
3. **更新 #1 项目笔记**：
   - 更新「当前状态 / 最新提交 / 下一步」；
   - 在「§9 提交日志」顶部追加一条：日期、Commit、分支、改动、验证、下一步；
   - 更新进度看板（Step 状态/日期）；
   - 如涉及流程/环境/已知限制，同步 §3、§8、§5。
4. **在 #1 追加一条评论**（与提交日志要点一致，便于时间线追踪）：
   ```powershell
   node scripts/github/issue.mjs comment 1 --body-file "$env:TEMP\commit-note.md"
   ```
5. **验证**：
   ```powershell
   node scripts/github/issue.mjs view 3
   node scripts/github/issue.mjs list --labels api-doc
   ```
   确认 Issue 更新成功；若失败，修复后再继续下一步。

### 4.3 提交后检查清单

- [ ] 代码已推送，远端分支包含该 Commit；
- [ ] 对应 API Issue 正文 / 变更记录已更新；
- [ ] #2 变更日志已加一行；
- [ ] #1 当前状态 + 提交日志已更新，并追加评论；
- [ ] 本地 `docs/03`、`docs/04`、`AGENT.md` 与 Issue 一致；
- [ ] 没有把 token/密码/临时文件提交进仓库。

---

## 5. 使用 Issue 维护脚本

脚本：`scripts/github/issue.mjs`（Node 22，凭据从 Git Credential Manager 读取，**不打印 token**）。

```powershell
# 列表 / 查看
node scripts/github/issue.mjs list --labels api-doc
node scripts/github/issue.mjs list --labels project-notes
node scripts/github/issue.mjs view 3

# 更新正文（先写好 UTF-8 markdown 文件，不要直接把大段正文塞进命令行）
node scripts/github/issue.mjs edit 3 --body-file "$env:TEMP\api-step1.md"

# 评论
node scripts/github/issue.mjs comment 1 --body-file "$env:TEMP\commit-note.md"

# 创建新 Issue（如后续 Step 的 api-doc）
node scripts/github/issue.mjs create --title "【接口契约】Step 2 ..." --body-file "$env:TEMP\api-step2.md" --labels api-doc,backend,step-2

# 添加 api-ready（注意 --labels 是整体替换，要保留原有标签）
node scripts/github/issue.mjs edit 3 --labels api-doc,backend,step-1,api-ready

# 关闭 / 重开
node scripts/github/issue.mjs close 3
node scripts/github/issue.mjs reopen 3
```

说明：

- `edit --body-file` / `comment --body-file` 读取 UTF-8 文件，适合长篇中文 Markdown；
- `--repo owner/name` 可覆盖默认仓库；`GITHUB_REPO` 环境变量也可覆盖；
- 凭据缺失/失效时脚本会报错；先确认 `git credential-manager github list` 有 `zheng-sijin`；
- 若需要手写复杂请求（GraphQL pin 等），可从 GCM 取 token 调用 GitHub API，但**不要打印/提交 token**。

### 5.1 凭据（不要外泄）

```powershell
# 仅供脚本/临时使用；不要把输出粘贴到 Issue/聊天/代码
$cred = "protocol=https`nhost=github.com`n`n" | git credential fill
$token = ($cred | Where-Object { $_ -match '^password=' }) -replace '^password=',''
```

- 本机 GCM 已存有 `zheng-sijin` 的 GitHub 授权（`repo` scope），用于 git 与 Issue API；
- 禁止把 token、密码、`.env`、私钥提交到仓库或写入 Issue；
- 如果 API 返回 401：让用户重新授权（或运行 `git credential-manager github login --device --force` 按提示完成），**不要**在聊天里索要/粘贴 token（除非用户主动选择 PAT）。

---

## 6. `api-doc` Issue 的必备内容

每个 Step / 模块的接口文档 Issue 至少包含：

1. **状态与范围**：开发中 / `api-ready`；对应分支、Step、前置依赖；不在范围的接口；
2. **端点清单**：方法、路径、权限、说明、状态；
3. **认证与令牌**（如涉及）：TTL、轮换、黑名单、刷新语义；
4. **每个接口**：
   - 请求：字段、类型、必填、校验、示例；
   - 响应：结构、字段说明、示例（含分页/空值）；
   - 错误码与 HTTP 状态对应；
   - 特殊行为：幂等、并发、排序、过滤、状态机、降级；
   - 已知限制；
5. **错误码变化**：新增/变更同步 `ErrorCode`、`docs/03 §1.4`、#2 总览；
6. **前端对接要点**：token 处理、并发刷新、登出清理、表单校验、动态菜单、错误展示等；
7. **验收记录**：实际命令与关键输出摘要、日期、Commit；
8. **变更记录**：每次提交追加一行；
9. **完成标准**：验收项全部勾选 + 单测通过 + 文档同步 → 标 `api-ready`。

---

## 7. 后端 → 前端交接

后端全部 Step 完成（或某一模块稳定）后：

1. 后端最新代码合入 `main`（在 Issue 中记录合并 Commit）；
2. 所有 `api-doc` Issue 补齐并打 `api-ready`；#2 索引全部更新；
3. #1 更新为「后端完成，待前端」，写清前端启动步骤与契约阅读顺序；
4. 通知前端 Agent；前端从 `main` 切 `frontend/dev`；
5. 前端只改 `frontend/`；发现契约不一致 → 在对应 Issue 评论，由后端确认并更新契约后再实现；
6. 前端每完成一个模块，在对应 API Issue 评论对接状态，并同步 Issue 提交记录。

**前端禁止**：直接读后端源码猜字段；在后端未完成时依赖未 `api-ready` 的 Issue 开发；修改后端契约而不更新 Issue。

---

## 8. 当前状态（2026-12-22，暂停等待确认）

- 仓库、`main`、`backend/dev` 已建立并推送；
- Issue #1/#2/#3 已创建并置顶 #1/#2；标签已建；
- 工作流脚本 `scripts/github/issue.mjs` 已加入本仓库；
- Step 1 已完成并验收：`mvn test` 113 tests、`scripts/smoke-step1.ps1` 85/0、Flyway V1–V3；#3 已定稿并标 `api-ready`（验收记录与变更日志在 Issue 中）；
- **流程 v2 已生效并已记录**（`PROJECT_NOTES.md`、`docs/plans/README.md`、本文 §0、AGENT.md §7、docs/04 §0）；
- **已暂停**：Step 2 **尚未开始**（无代码、无 Step 2 `api-doc` Issue、无开发任务）；等待用户确认流程，随后 Lead 先提交 Step 2 任务拆分 + 方案，经用户确认后再开发；
- 下一步：Step 2 方案审批 → 开发 → 验收 → 同步 Issue。
