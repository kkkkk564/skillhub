-- 测试专用表结构（H2 MySQL 模式）：与生产 schema.sql 字段保持一致，去掉 MySQL 专有表选项
CREATE TABLE IF NOT EXISTS users (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    email               VARCHAR(120) NOT NULL,
    nickname            VARCHAR(40)  NOT NULL,
    password_hash       VARCHAR(255)          DEFAULT NULL,
    avatar_color        VARCHAR(16)  NOT NULL DEFAULT '#5B8DEF',
    role                VARCHAR(16)  NOT NULL DEFAULT 'user',
    status              VARCHAR(16)  NOT NULL DEFAULT 'active',
    failed_attempts     INT          NOT NULL DEFAULT 0,
    locked_until        VARCHAR(32)           DEFAULT NULL,
    nickname_updated_at VARCHAR(32)           DEFAULT NULL,
    avatar_data         CLOB                  DEFAULT NULL,
    avatar_updated_at   VARCHAR(32)           DEFAULT NULL,
    created_at          VARCHAR(32)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (email),
    UNIQUE (nickname)
);

CREATE TABLE IF NOT EXISTS skills (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    author_id       BIGINT       NOT NULL,
    name            VARCHAR(40)  NOT NULL,
    description     VARCHAR(200) NOT NULL,
    content_md      CLOB         NOT NULL,
    version         VARCHAR(20)  NOT NULL,
    status          VARCHAR(16)  NOT NULL DEFAULT 'pending',
    reject_reason   VARCHAR(300)          DEFAULT NULL,
    takedown_reason VARCHAR(300)          DEFAULT NULL,
    use_count       INT          NOT NULL DEFAULT 0,
    report_count    INT          NOT NULL DEFAULT 0,
    created_at      VARCHAR(32)  NOT NULL,
    updated_at      VARCHAR(32)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_skills_author FOREIGN KEY (author_id) REFERENCES users (id)
);