-- =====================================================================
-- 校园课程抢选平台 初始库表结构  V1
-- 约定：
--   1. 主键统一 bigint auto_increment；表名/字段名 snake_case；
--   2. 逻辑删除字段 deleted：0 正常 / 1 已删除（仅实体表需要）；
--   3. 时间字段 created_at / updated_at 由应用层与数据库同时兜底；
--   4. 不使用物理外键，关系由应用层保证（便于分库拆分与造数）。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 一、组织与账号
-- ---------------------------------------------------------------------

CREATE TABLE sys_department (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    code       VARCHAR(32) NOT NULL COMMENT '学院编码',
    name       VARCHAR(64) NOT NULL COMMENT '学院名称',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted    TINYINT     NOT NULL DEFAULT 0 COMMENT '逻辑删除：0否 1是',
    PRIMARY KEY (id),
    UNIQUE KEY uk_department_code (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '学院';

CREATE TABLE sys_major (
    id             BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    department_id  BIGINT      NOT NULL COMMENT '所属学院',
    code           VARCHAR(32) NOT NULL COMMENT '专业编码',
    name           VARCHAR(64) NOT NULL COMMENT '专业名称',
    duration_years TINYINT     NOT NULL DEFAULT 4 COMMENT '学制（年）',
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted        TINYINT     NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_major_code (code),
    KEY idx_major_department (department_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '专业';

CREATE TABLE sys_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username      VARCHAR(64)  NOT NULL COMMENT '登录账号',
    password      VARCHAR(100) NOT NULL COMMENT 'BCrypt 密文',
    real_name     VARCHAR(64)  NOT NULL COMMENT '真实姓名',
    user_type     VARCHAR(16)  NOT NULL COMMENT '账号类型：STUDENT/TEACHER/ADMIN',
    email         VARCHAR(128)          DEFAULT NULL,
    phone         VARCHAR(32)           DEFAULT NULL,
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1正常 0禁用',
    last_login_at DATETIME              DEFAULT NULL COMMENT '最近登录时间',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted       TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    KEY idx_user_type (user_type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统用户';

CREATE TABLE sys_role (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    code        VARCHAR(32) NOT NULL COMMENT '角色编码，如 ADMIN/STUDENT/TEACHER',
    name        VARCHAR(64) NOT NULL COMMENT '角色名称',
    description VARCHAR(255)         DEFAULT NULL,
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT     NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色';

CREATE TABLE sys_user_role (
    user_id    BIGINT   NOT NULL COMMENT '用户 id',
    role_id    BIGINT   NOT NULL COMMENT '角色 id',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, role_id),
    KEY idx_user_role_role (role_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户-角色关联';

CREATE TABLE sys_menu (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    parent_id  BIGINT       NOT NULL DEFAULT 0 COMMENT '父级菜单 id，0 为根',
    name       VARCHAR(64)  NOT NULL COMMENT '菜单名称',
    path       VARCHAR(128)          DEFAULT NULL COMMENT '前端路由路径',
    permission VARCHAR(128)          DEFAULT NULL COMMENT '权限标识，如 course:create',
    icon       VARCHAR(64)           DEFAULT NULL COMMENT '图标',
    type       TINYINT      NOT NULL DEFAULT 2 COMMENT '1目录 2菜单 3按钮',
    sort       INT          NOT NULL DEFAULT 0 COMMENT '排序',
    status     TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted    TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_menu_parent (parent_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '菜单/权限';

CREATE TABLE sys_role_menu (
    role_id    BIGINT   NOT NULL COMMENT '角色 id',
    menu_id    BIGINT   NOT NULL COMMENT '菜单 id',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (role_id, menu_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色-菜单关联';

CREATE TABLE sys_config (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    config_key   VARCHAR(64)  NOT NULL COMMENT '配置键',
    config_value VARCHAR(512) NOT NULL COMMENT '配置值',
    description  VARCHAR(255)          DEFAULT NULL,
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_config_key (config_key)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统配置（键值）';

CREATE TABLE student_info (
    id                      BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id                 BIGINT       NOT NULL COMMENT '关联 sys_user.id',
    student_no              VARCHAR(32)  NOT NULL COMMENT '学号',
    major_id                BIGINT       NOT NULL COMMENT '专业 id',
    grade                   SMALLINT     NOT NULL COMMENT '年级，如 2024',
    class_name              VARCHAR(64)           DEFAULT NULL COMMENT '行政班',
    enrollment_year         SMALLINT     NOT NULL COMMENT '入学年份',
    max_credits_per_term    DECIMAL(4, 1) NOT NULL DEFAULT 30.0 COMMENT '本学期选课学分上限（可按学生覆盖）',
    created_at              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted                 TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_user (user_id),
    UNIQUE KEY uk_student_no (student_no),
    KEY idx_student_major (major_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '学生档案';

CREATE TABLE teacher_info (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id       BIGINT      NOT NULL COMMENT '关联 sys_user.id',
    title         VARCHAR(32)          DEFAULT NULL COMMENT '职称',
    department_id BIGINT      NOT NULL COMMENT '所属学院 id',
    created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted       TINYINT     NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_teacher_user (user_id),
    KEY idx_teacher_department (department_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '教师档案';

-- ---------------------------------------------------------------------
-- 二、学期与课程
-- ---------------------------------------------------------------------

CREATE TABLE sys_term (
    id                 BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    code               VARCHAR(32) NOT NULL COMMENT '学期编码，如 2026-2027-2',
    name               VARCHAR(64) NOT NULL COMMENT '学期名称',
    start_date         DATE        NOT NULL COMMENT '学期开始日期',
    end_date           DATE        NOT NULL COMMENT '学期结束日期',
    selection_start_at DATETIME    NOT NULL COMMENT '选课开放时间',
    selection_end_at   DATETIME    NOT NULL COMMENT '选课截止时间',
    status             TINYINT     NOT NULL DEFAULT 0 COMMENT '0未开始 1选课中 2已结束',
    created_at         DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_term_code (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '学期';

CREATE TABLE course (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    code          VARCHAR(32)  NOT NULL COMMENT '课程编号',
    name          VARCHAR(128) NOT NULL COMMENT '课程名称',
    credit        DECIMAL(4, 1) NOT NULL COMMENT '学分',
    hours         SMALLINT     NOT NULL COMMENT '总学时',
    course_type   VARCHAR(16)  NOT NULL COMMENT 'REQUIRED 必修 / ELECTIVE 选修 / GENERAL 通识',
    department_id BIGINT       NOT NULL COMMENT '开课学院',
    description   TEXT                  COMMENT '课程简介',
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted       TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_course_code (code),
    KEY idx_course_department (department_id),
    KEY idx_course_type (course_type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '课程';

CREATE TABLE course_prerequisite (
    id                    BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    course_id             BIGINT   NOT NULL COMMENT '课程 id',
    prerequisite_course_id BIGINT  NOT NULL COMMENT '先修课程 id',
    created_at            DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_course_prereq (course_id, prerequisite_course_id),
    KEY idx_prereq_course (prerequisite_course_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '课程先修关系';

CREATE TABLE teaching_class (
    id             BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    term_id        BIGINT      NOT NULL COMMENT '学期 id',
    course_id      BIGINT      NOT NULL COMMENT '课程 id',
    teacher_id     BIGINT      NOT NULL COMMENT '授课教师（sys_user.id）',
    class_no       VARCHAR(32) NOT NULL COMMENT '教学班号，如 01',
    capacity       INT         NOT NULL DEFAULT 0 COMMENT '容量',
    selected_count INT         NOT NULL DEFAULT 0 COMMENT '已选人数',
    status         TINYINT     NOT NULL DEFAULT 1 COMMENT '1开放选课 0关闭',
    version        INT         NOT NULL DEFAULT 0 COMMENT '乐观锁版本号（DB 兜底路径使用）',
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted        TINYINT     NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_teaching_class (term_id, course_id, class_no),
    KEY idx_tc_term (term_id),
    KEY idx_tc_course (course_id),
    KEY idx_tc_teacher (teacher_id),
    CONSTRAINT chk_tc_capacity CHECK (selected_count >= 0 AND selected_count <= capacity)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '教学班（选课的基本单位）';

CREATE TABLE teaching_class_schedule (
    id                BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    teaching_class_id BIGINT      NOT NULL COMMENT '教学班 id',
    day_of_week       TINYINT     NOT NULL COMMENT '星期几：1-7',
    start_section     TINYINT     NOT NULL COMMENT '起始节次',
    end_section       TINYINT     NOT NULL COMMENT '结束节次',
    week_start        TINYINT     NOT NULL DEFAULT 1 COMMENT '起始周',
    week_end          TINYINT     NOT NULL DEFAULT 16 COMMENT '结束周',
    location          VARCHAR(64)          DEFAULT NULL COMMENT '上课地点',
    created_at        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_tcs_class (teaching_class_id),
    CONSTRAINT chk_tcs_day CHECK (day_of_week BETWEEN 1 AND 7),
    CONSTRAINT chk_tcs_section CHECK (start_section > 0 AND start_section <= end_section)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '教学班上课时间（一个教学班可有多个时间段）';

-- ---------------------------------------------------------------------
-- 三、选课与成绩
-- ---------------------------------------------------------------------

CREATE TABLE course_selection (
    id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id        BIGINT       NOT NULL COMMENT '学生 user id',
    term_id           BIGINT       NOT NULL COMMENT '学期 id',
    teaching_class_id BIGINT       NOT NULL COMMENT '教学班 id',
    course_id         BIGINT       NOT NULL COMMENT '课程 id（冗余，便于按课统计）',
    credit            DECIMAL(4, 1) NOT NULL COMMENT '选课时学分快照',
    selected_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '选课时间',
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_selection_student_class (student_id, teaching_class_id),
    KEY idx_selection_student_term (student_id, term_id),
    KEY idx_selection_term_course (term_id, course_id),
    KEY idx_selection_class (teaching_class_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '选课记录（仅保留生效记录，退课物理删除并写日志）';

CREATE TABLE selection_log (
    id                BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id        BIGINT      NOT NULL COMMENT '学生 user id',
    term_id           BIGINT               DEFAULT NULL,
    teaching_class_id BIGINT               DEFAULT NULL,
    action            VARCHAR(16) NOT NULL COMMENT 'SELECT / DROP',
    result            VARCHAR(16) NOT NULL COMMENT 'SUCCESS / FAIL',
    reason_code       VARCHAR(64)          DEFAULT NULL COMMENT '失败原因码，见 ErrorCode',
    reason_message    VARCHAR(255)         DEFAULT NULL,
    request_id        VARCHAR(64)          DEFAULT NULL COMMENT '幂等/追踪用请求号',
    client_ip         VARCHAR(64)          DEFAULT NULL,
    created_at        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_sl_student (student_id, created_at),
    KEY idx_sl_class (teaching_class_id),
    KEY idx_sl_result (result, reason_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '选课审计日志（成功与失败都记录）';

CREATE TABLE student_course_record (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id BIGINT       NOT NULL COMMENT '学生 user id',
    course_id  BIGINT       NOT NULL COMMENT '课程 id',
    term_id    BIGINT       NOT NULL COMMENT '学期 id',
    score      DECIMAL(5, 1)         DEFAULT NULL COMMENT '成绩',
    passed     TINYINT      NOT NULL DEFAULT 0 COMMENT '是否通过：0未通过/未出分 1通过',
    credits    DECIMAL(4, 1) NOT NULL COMMENT '获得学分',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_scr_student_course_term (student_id, course_id, term_id),
    KEY idx_scr_student (student_id),
    KEY idx_scr_course (course_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '学生已修课程（先修校验依据）';

CREATE TABLE selection_waitlist (
    id                BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id        BIGINT      NOT NULL COMMENT '学生 user id',
    term_id           BIGINT      NOT NULL COMMENT '学期 id',
    teaching_class_id BIGINT      NOT NULL COMMENT '教学班 id',
    queue_no          INT         NOT NULL COMMENT '候补序号（越小越靠前）',
    status            VARCHAR(16) NOT NULL DEFAULT 'WAITING' COMMENT 'WAITING/OFFERED/EXPIRED/CANCELLED',
    offered_at        DATETIME             DEFAULT NULL COMMENT '补位通知时间',
    expire_at         DATETIME             DEFAULT NULL COMMENT '补位保留截止时间',
    created_at        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_waitlist_student_class (student_id, teaching_class_id),
    KEY idx_waitlist_class_status (teaching_class_id, status, queue_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '候补队列（P2 扩展）';

-- ---------------------------------------------------------------------
-- 四、AI 选课顾问
-- ---------------------------------------------------------------------

CREATE TABLE ai_conversation (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id      BIGINT       NOT NULL COMMENT '所属用户',
    title        VARCHAR(128) NOT NULL DEFAULT '新会话' COMMENT '会话标题',
    model        VARCHAR(64)           DEFAULT NULL COMMENT '使用的模型',
    total_tokens INT          NOT NULL DEFAULT 0 COMMENT '累计 token 数',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted      TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_ai_conv_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'AI 会话';

CREATE TABLE ai_message (
    id                BIGINT     NOT NULL AUTO_INCREMENT COMMENT '主键',
    conversation_id   BIGINT     NOT NULL COMMENT '会话 id',
    role              VARCHAR(16) NOT NULL COMMENT 'USER/ASSISTANT/SYSTEM',
    content           MEDIUMTEXT NOT NULL COMMENT '消息内容',
    prompt_tokens     INT        NOT NULL DEFAULT 0,
    completion_tokens INT        NOT NULL DEFAULT 0,
    latency_ms        INT                 DEFAULT NULL COMMENT '模型响应耗时',
    created_at        DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_ai_msg_conv (conversation_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'AI 消息';

-- ---------------------------------------------------------------------
-- 五、异步可靠性与审计
-- ---------------------------------------------------------------------

CREATE TABLE outbox_message (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    message_id    VARCHAR(64) NOT NULL COMMENT '业务消息 id（幂等）',
    topic         VARCHAR(64) NOT NULL COMMENT '主题/事件类型',
    payload       JSON                 COMMENT '消息体',
    status        TINYINT     NOT NULL DEFAULT 0 COMMENT '0待投递 1已投递 2失败',
    retry_count   INT         NOT NULL DEFAULT 0,
    next_retry_at DATETIME             DEFAULT NULL,
    created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_outbox_message (message_id),
    KEY idx_outbox_status (status, next_retry_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '本地消息表（非核心链路异步事件的可靠性保障）';

CREATE TABLE sys_operation_log (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id      BIGINT                DEFAULT NULL,
    username     VARCHAR(64)           DEFAULT NULL,
    method       VARCHAR(200)          DEFAULT NULL COMMENT '类名.方法名',
    path         VARCHAR(255)          DEFAULT NULL COMMENT '请求路径',
    action       VARCHAR(64)           DEFAULT NULL COMMENT '业务动作',
    request_body TEXT,
    ip           VARCHAR(64)           DEFAULT NULL,
    cost_ms      INT                   DEFAULT NULL,
    success      TINYINT      NOT NULL DEFAULT 1,
    error_msg    VARCHAR(500)          DEFAULT NULL,
    trace_id     VARCHAR(64)           DEFAULT NULL,
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_oplog_user (user_id, created_at),
    KEY idx_oplog_time (created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '操作日志';

CREATE TABLE sys_login_log (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id    BIGINT                DEFAULT NULL,
    username   VARCHAR(64)           DEFAULT NULL,
    success    TINYINT      NOT NULL DEFAULT 1,
    ip         VARCHAR(64)           DEFAULT NULL,
    user_agent VARCHAR(255)          DEFAULT NULL,
    message    VARCHAR(255)          DEFAULT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_loginlog_username (username, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '登录日志';
