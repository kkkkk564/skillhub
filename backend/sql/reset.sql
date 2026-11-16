-- 清空并重建 skillhub 库（本地测试用，生产不要执行）
--   mysql -u root -p < sql/reset.sql
-- 之后重启应用，schema.sql 会重建 8 张表。

DROP DATABASE IF EXISTS skillhub;
CREATE DATABASE skillhub
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;
