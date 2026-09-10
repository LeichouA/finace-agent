-- ============================================================================
-- Finance Agent 数据库初始化入口
-- ============================================================================
-- 旧版脚本中的 fa_account、fa_account_balance、fa_voucher、fa_voucher_entry
-- 已退出目标架构。当前财务业务域只保留租户化报表表 fa_report。
--
-- 注意：下面的 SOURCE 是 MySQL 命令行客户端指令，不是标准 SQL，也不适用于 Flyway。
-- 在 docs/sql 目录内通过 mysql 客户端执行本文件，或直接执行目标脚本：
--
--   mysql ... < V2__tenant_security_report_only.sql
--
-- 目标脚本包含 DROP TABLE。执行前必须完成备份并由 DBA 确认环境。
-- ============================================================================

SOURCE V2__tenant_security_report_only.sql;
