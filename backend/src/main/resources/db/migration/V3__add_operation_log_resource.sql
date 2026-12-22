-- =====================================================================
-- V3：操作日志补充业务资源标识 resource（Step 1 操作日志）
--
-- 背景：@OperationLog(action = "新增课程", resource = "course") 需要记录
--       操作所属的业务资源，便于按资源（course/user/...）检索审计记录。
-- 说明：迁移只增不改；本脚本仅追加一列，不改动既有列与索引。
-- =====================================================================

ALTER TABLE sys_operation_log
    ADD COLUMN resource VARCHAR(64) DEFAULT NULL COMMENT '业务资源标识，如 course/user' AFTER action;
