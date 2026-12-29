-- 技能共享平台数据库结构（MySQL 8，utf8mb4）
-- 时间统一存 UTC ISO8601 字符串（2026-11-15T02:47:28.123Z），定宽，可直接按字符串排序。
-- 本文件可重复执行：表与索引都用 IF NOT EXISTS / 内联 KEY。

CREATE TABLE IF NOT EXISTS users (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    email               VARCHAR(120) NOT NULL,
    nickname            VARCHAR(40)  NOT NULL,
    password_hash       VARCHAR(255)          DEFAULT NULL,
    avatar_color        VARCHAR(16)  NOT NULL DEFAULT '#5B8DEF',
    role                VARCHAR(16)  NOT NULL DEFAULT 'user',
    status              VARCHAR(16)  NOT NULL DEFAULT 'active',
    contactable         TINYINT(1)   NOT NULL DEFAULT 1,
    failed_attempts     INT          NOT NULL DEFAULT 0,
    locked_until        VARCHAR(32)           DEFAULT NULL,
    nickname_updated_at VARCHAR(32)           DEFAULT NULL,
    avatar_data         MEDIUMTEXT            DEFAULT NULL,
    avatar_updated_at   VARCHAR(32)           DEFAULT NULL,
    created_at          VARCHAR(32)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_email (email),
    UNIQUE KEY uk_users_nickname (nickname),
    KEY idx_users_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS sessions (
    token      VARCHAR(64) NOT NULL,
    user_id    BIGINT      NOT NULL,
    created_at VARCHAR(32) NOT NULL,
    expires_at VARCHAR(32) NOT NULL,
    PRIMARY KEY (token),
    KEY idx_sessions_user (user_id),
    KEY idx_sessions_expires (expires_at),
    CONSTRAINT fk_sessions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS email_codes (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    email      VARCHAR(120) NOT NULL,
    code_hash  VARCHAR(64)  NOT NULL,
    scene      VARCHAR(16)  NOT NULL,
    attempts   INT          NOT NULL DEFAULT 0,
    expires_at VARCHAR(32)  NOT NULL,
    used_at    VARCHAR(32)           DEFAULT NULL,
    created_at VARCHAR(32)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_email_codes_lookup (email, scene, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS skills (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    author_id       BIGINT       NOT NULL,
    name            VARCHAR(40)  NOT NULL,
    description     VARCHAR(200) NOT NULL,
    content_md      MEDIUMTEXT   NOT NULL,
    version         VARCHAR(20)  NOT NULL,
    status          VARCHAR(16)  NOT NULL DEFAULT 'pending',
    reject_reason   VARCHAR(300)          DEFAULT NULL,
    takedown_reason VARCHAR(300)          DEFAULT NULL,
    use_count       INT          NOT NULL DEFAULT 0,
    report_count    INT          NOT NULL DEFAULT 0,
    created_at      VARCHAR(32)  NOT NULL,
    updated_at      VARCHAR(32)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_skills_status (status, created_at),
    KEY idx_skills_author (author_id, status),
    KEY idx_skills_hot (status, use_count),
    CONSTRAINT fk_skills_author FOREIGN KEY (author_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS skill_uses (
    user_id    BIGINT      NOT NULL,
    skill_id   BIGINT      NOT NULL,
    created_at VARCHAR(32) NOT NULL,
    PRIMARY KEY (user_id, skill_id),
    KEY idx_skill_uses_skill (skill_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS favorites (
    user_id    BIGINT      NOT NULL,
    skill_id   BIGINT      NOT NULL,
    created_at VARCHAR(32) NOT NULL,
    PRIMARY KEY (user_id, skill_id),
    KEY idx_favorites_user_time (user_id, created_at),
    KEY idx_favorites_skill (skill_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS reports (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    skill_id    BIGINT      NOT NULL,
    reporter_id BIGINT      NOT NULL,
    reason      VARCHAR(16) NOT NULL,
    detail      VARCHAR(500)         DEFAULT NULL,
    status      VARCHAR(16) NOT NULL DEFAULT 'pending',
    handled_by  BIGINT               DEFAULT NULL,
    handled_at  VARCHAR(32)          DEFAULT NULL,
    created_at  VARCHAR(32) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_reports_reporter_skill (reporter_id, skill_id),
    KEY idx_reports_status (status, skill_id),
    KEY idx_reports_skill (skill_id),
    CONSTRAINT fk_reports_skill FOREIGN KEY (skill_id) REFERENCES skills (id),
    CONSTRAINT fk_reports_reporter FOREIGN KEY (reporter_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS audit_logs (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    admin_id    BIGINT       NOT NULL,
    action      VARCHAR(40)  NOT NULL,
    target_type VARCHAR(16)  NOT NULL,
    target_id   BIGINT       NOT NULL,
    note        VARCHAR(300)          DEFAULT NULL,
    created_at  VARCHAR(32)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_audit_created (created_at),
    KEY idx_audit_admin (admin_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- 公告：管理员在「发现」页公告弹窗里发布，所有用户可见（读取不需要登录）
CREATE TABLE IF NOT EXISTS announcements (
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    author_id  BIGINT        NOT NULL,
    title      VARCHAR(60)   NOT NULL,
    content    VARCHAR(2000) NOT NULL,
    created_at VARCHAR(32)   NOT NULL,
    image_data       MEDIUMTEXT  NULL,
    image_mime       VARCHAR(32) NULL,
    image_updated_at VARCHAR(32) NULL,
    PRIMARY KEY (id),
    KEY idx_announcements_created (created_at, id),
    CONSTRAINT fk_announcements_author FOREIGN KEY (author_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- 旧库升级：同上，幂等补齐公告配图三列
SET @has_notice_img = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'announcements' AND column_name = 'image_data');
SET @ddl = IF(@has_notice_img = 0,
    'ALTER TABLE announcements ADD COLUMN image_data MEDIUMTEXT NULL, ADD COLUMN image_mime VARCHAR(32) NULL, ADD COLUMN image_updated_at VARCHAR(32) NULL',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 旧库升级：CREATE TABLE IF NOT EXISTS 不会给已存在的表加列，这里幂等补齐头像两列
SET @has_avatar_col = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'users' AND column_name = 'avatar_data');
SET @ddl = IF(@has_avatar_col = 0,
    'ALTER TABLE users ADD COLUMN avatar_data MEDIUMTEXT NULL, ADD COLUMN avatar_updated_at VARCHAR(32) NULL',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
