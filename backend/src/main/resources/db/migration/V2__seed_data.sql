-- =====================================================================
-- 种子数据：演示账号、院系专业、学期、课程、教学班、课表时间、先修关系、少量选课记录
-- 演示账号（密码均为 123456，BCrypt 密文）：
--   admin / 123456      系统管理员
--   student01 / 123456  学生（软件工程 2024 级）
--   teacher01 / 123456  教师
--   teacher02 / 123456  教师
-- =====================================================================

INSERT INTO sys_department (id, code, name) VALUES
    (1, 'CS', '计算机科学与技术学院'),
    (2, 'MATH', '数学与统计学院'),
    (3, 'FL', '外国语学院');

INSERT INTO sys_major (id, department_id, code, name, duration_years) VALUES
    (1, 1, 'SE', '软件工程', 4),
    (2, 1, 'CS', '计算机科学与技术', 4),
    (3, 1, 'DS', '数据科学与大数据技术', 4);

INSERT INTO sys_user (id, username, password, real_name, user_type, email, status) VALUES
    (1, 'admin', '$2a$10$WmWPvEp1J509jIKk1pJwK./xxKEouhqo.x/7YE3pKQvI/D4wkGZhm', '系统管理员', 'ADMIN', 'admin@campus.edu', 1),
    (2, 'student01', '$2a$10$WmWPvEp1J509jIKk1pJwK./xxKEouhqo.x/7YE3pKQvI/D4wkGZhm', '李同学', 'STUDENT', 'student01@campus.edu', 1),
    (3, 'teacher01', '$2a$10$WmWPvEp1J509jIKk1pJwK./xxKEouhqo.x/7YE3pKQvI/D4wkGZhm', '王老师', 'TEACHER', 'teacher01@campus.edu', 1),
    (4, 'teacher02', '$2a$10$WmWPvEp1J509jIKk1pJwK./xxKEouhqo.x/7YE3pKQvI/D4wkGZhm', '赵老师', 'TEACHER', 'teacher02@campus.edu', 1);

INSERT INTO sys_role (id, code, name, description) VALUES
    (1, 'ADMIN', '系统管理员', '维护课程、教学班、学期与用户'),
    (2, 'STUDENT', '学生', '浏览课程、选课、退课、查课表'),
    (3, 'TEACHER', '教师', '查看本人教学班选课情况');

INSERT INTO sys_user_role (user_id, role_id) VALUES
    (1, 1),
    (2, 2),
    (3, 3),
    (4, 3);

INSERT INTO student_info (id, user_id, student_no, major_id, grade, class_name, enrollment_year, max_credits_per_term) VALUES
    (1, 2, '2024010101', 1, 2024, '软件2401', 2024, 30.0);

INSERT INTO teacher_info (id, user_id, title, department_id) VALUES
    (1, 3, '副教授', 1),
    (2, 4, '讲师', 1);

-- 学期：term 1 已结束（用于历史成绩），term 2 选课中（演示主场景）
INSERT INTO sys_term (id, code, name, start_date, end_date, selection_start_at, selection_end_at, status) VALUES
    (1, '2025-2026-2', '2025-2026学年第二学期', '2026-02-23', '2026-07-05', '2026-01-05 08:00:00', '2026-02-20 23:59:59', 2),
    (2, '2026-2027-2', '2026-2027学年第二学期', '2027-02-22', '2027-07-04', '2026-12-01 08:00:00', '2027-01-15 23:59:59', 1);

INSERT INTO course (id, code, name, credit, hours, course_type, department_id, description, status) VALUES
    (1, 'CS1001', '数据结构', 4.0, 64, 'REQUIRED', 1, '线性表、树、图与查找排序，是后续专业课程的基石。', 1),
    (2, 'CS1002', '计算机网络', 3.5, 56, 'REQUIRED', 1, 'TCP/IP 协议栈与网络编程基础。', 1),
    (3, 'CS1003', '操作系统', 4.0, 64, 'REQUIRED', 1, '进程、内存、文件系统与并发控制。', 1),
    (4, 'CS1004', '数据库原理', 3.5, 56, 'REQUIRED', 1, '关系模型、SQL、事务与索引优化。', 1),
    (5, 'CS1005', '软件工程导论', 3.0, 48, 'REQUIRED', 1, '软件生命周期、需求工程与项目管理。', 1),
    (6, 'CS2001', '机器学习', 3.0, 48, 'ELECTIVE', 1, '监督学习、无监督学习与模型评估。', 1),
    (7, 'MA1001', '高等数学A（上）', 5.0, 80, 'REQUIRED', 2, '极限、导数、积分与多元微分。', 1),
    (8, 'FL1001', '大学英语（二）', 2.0, 32, 'GENERAL', 3, '学术英语读写与听说训练。', 1);

INSERT INTO course_prerequisite (course_id, prerequisite_course_id) VALUES
    (3, 1),
    (4, 1),
    (6, 1),
    (6, 7);

INSERT INTO teaching_class (id, term_id, course_id, teacher_id, class_no, capacity, selected_count, status) VALUES
    (1, 2, 1, 3, '01', 60, 12, 1),
    (2, 2, 1, 4, '02', 60, 30, 1),
    (3, 2, 2, 3, '01', 50, 45, 1),
    (4, 2, 3, 4, '01', 40, 40, 1),
    (5, 2, 4, 3, '01', 45, 10, 1),
    (6, 2, 5, 4, '01', 80, 20, 1),
    (7, 2, 6, 3, '01', 30, 5, 1),
    (8, 2, 7, 4, '01', 100, 50, 1),
    (9, 2, 8, 3, '01', 90, 33, 1);

INSERT INTO teaching_class_schedule (teaching_class_id, day_of_week, start_section, end_section, week_start, week_end, location) VALUES
    (1, 1, 1, 2, 1, 16, '教A-101'),
    (2, 2, 3, 4, 1, 16, '教A-102'),
    (3, 3, 1, 2, 1, 16, '教B-201'),
    (4, 4, 3, 4, 1, 16, '教B-202'),
    (5, 5, 1, 2, 1, 16, '教C-301'),
    (6, 1, 5, 6, 1, 16, '教A-201'),
    (7, 2, 1, 2, 1, 16, '教D-401'),
    (8, 3, 3, 4, 1, 16, '教A-301'),
    (9, 5, 3, 4, 1, 16, '教D-101');

-- 学生已修课程（先修校验依据）
INSERT INTO student_course_record (student_id, course_id, term_id, score, passed, credits) VALUES
    (2, 1, 1, 88.0, 1, 4.0),
    (2, 7, 1, 82.0, 1, 5.0);

-- 一条已选记录，便于前端演示“已选/退课”
INSERT INTO course_selection (student_id, term_id, teaching_class_id, course_id, credit) VALUES
    (2, 2, 6, 5, 3.0);

-- 菜单与权限（供后续动态路由/按钮权限使用）
INSERT INTO sys_menu (id, parent_id, name, path, permission, icon, type, sort) VALUES
    (1, 0, '数据看板', '/dashboard', 'dashboard:view', 'DataBoard', 2, 1),
    (2, 0, '课程中心', '/courses', 'course:view', 'Reading', 2, 2),
    (3, 0, '选课中心', '/selections', 'selection:view', 'Tickets', 2, 3),
    (4, 0, '系统管理', '/system', NULL, 'Setting', 1, 9),
    (5, 4, '课程管理', '/system/courses', 'course:manage', 'Notebook', 2, 1),
    (6, 4, '用户管理', '/system/users', 'user:manage', 'User', 2, 2);

INSERT INTO sys_role_menu (role_id, menu_id) VALUES
    (1, 1), (1, 2), (1, 3), (1, 4), (1, 5), (1, 6),
    (2, 1), (2, 2), (2, 3),
    (3, 1), (3, 2);

INSERT INTO sys_config (config_key, config_value, description) VALUES
    ('max_credits_per_term', '30', '默认每学期选课学分上限，可按学生覆盖'),
    ('selection_waitlist_enabled', 'true', '是否启用候补队列（P2）'),
    ('ai_daily_token_limit', '200000', '单个用户每日 AI token 配额'),
    ('selection_hot_class_threshold', '20', '热门教学班判定阈值（分钟级选课人数）');
