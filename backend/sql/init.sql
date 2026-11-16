-- 初始化数据库与账号（用 root 或有权限的账号执行一次）
--   mysql -u root -p < sql/init.sql
-- 表结构不在这里建：应用启动时由 classpath:schema.sql 自动创建。

CREATE DATABASE IF NOT EXISTS skillhub
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

-- 应用专用账号：只有 skillhub 库的权限，不给全局权限
CREATE USER IF NOT EXISTS 'skillhub'@'localhost' IDENTIFIED BY 'skillhub2026';
CREATE USER IF NOT EXISTS 'skillhub'@'127.0.0.1' IDENTIFIED BY 'skillhub2026';
GRANT ALL PRIVILEGES ON skillhub.* TO 'skillhub'@'localhost';
GRANT ALL PRIVILEGES ON skillhub.* TO 'skillhub'@'127.0.0.1';
FLUSH PRIVILEGES;
