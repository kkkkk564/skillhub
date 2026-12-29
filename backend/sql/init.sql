-- 初始化数据库与账号（用 root 或有权限的账号执行一次）
--   mysql -u root -p < sql/init.sql
-- 表结构不在这里建：应用启动时由 classpath:schema.sql 自动创建。

CREATE DATABASE IF NOT EXISTS skillhub
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

-- 应用专用账号：只有 skillhub 库的权限，不给全局权限
-- ★ 执行前把两处 CHANGE_ME_STRONG_PASSWORD 替换为强密码，并与后端 DB_PASSWORD 环境变量保持一致
-- ★ 应用与 MySQL 不同机时：把 'localhost'/'127.0.0.1' 换成应用服务器 IP，并收紧防火墙
CREATE USER IF NOT EXISTS 'skillhub'@'localhost' IDENTIFIED BY 'CHANGE_ME_STRONG_PASSWORD';
CREATE USER IF NOT EXISTS 'skillhub'@'127.0.0.1' IDENTIFIED BY 'CHANGE_ME_STRONG_PASSWORD';
GRANT ALL PRIVILEGES ON skillhub.* TO 'skillhub'@'localhost';
GRANT ALL PRIVILEGES ON skillhub.* TO 'skillhub'@'127.0.0.1';
FLUSH PRIVILEGES;
