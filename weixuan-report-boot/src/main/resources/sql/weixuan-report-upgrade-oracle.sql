-- 微轩报表 · Oracle / 达梦 DM 升级脚本
-- 用于给旧版报表表补列；已经存在的列会报错，请按需注释后再执行。
-- 表前缀：weixuan_report_

ALTER TABLE weixuan_report_def ADD (display_name VARCHAR(200));
ALTER TABLE weixuan_report_def ADD (description VARCHAR(500));
ALTER TABLE weixuan_report_def ADD (category_id VARCHAR(64));
ALTER TABLE weixuan_report_def ADD (report_type VARCHAR(20) DEFAULT 'custom');
ALTER TABLE weixuan_report_def ADD (status VARCHAR(20) DEFAULT 'draft');
ALTER TABLE weixuan_report_def ADD (version INT DEFAULT 1);
ALTER TABLE weixuan_report_def ADD (created_by VARCHAR(100));
ALTER TABLE weixuan_report_def ADD (created_at VARCHAR(30));
ALTER TABLE weixuan_report_def ADD (updated_by VARCHAR(100));
ALTER TABLE weixuan_report_def ADD (updated_at VARCHAR(30));

ALTER TABLE weixuan_report_datasource ADD (display_name VARCHAR(200));
ALTER TABLE weixuan_report_datasource ADD (type VARCHAR(30));
ALTER TABLE weixuan_report_datasource ADD (description VARCHAR(500));
ALTER TABLE weixuan_report_datasource ADD (url VARCHAR(1000));
ALTER TABLE weixuan_report_datasource ADD (driver VARCHAR(200));
ALTER TABLE weixuan_report_datasource ADD (username VARCHAR(200));
ALTER TABLE weixuan_report_datasource ADD (password_enc CLOB);
ALTER TABLE weixuan_report_datasource ADD (enabled NUMBER(1) DEFAULT 1);
ALTER TABLE weixuan_report_datasource ADD (created_by VARCHAR(100));
ALTER TABLE weixuan_report_datasource ADD (created_at VARCHAR(30));
ALTER TABLE weixuan_report_datasource ADD (updated_by VARCHAR(100));
ALTER TABLE weixuan_report_datasource ADD (updated_at VARCHAR(30));

ALTER TABLE weixuan_report_dataset ADD (display_name VARCHAR(200));
ALTER TABLE weixuan_report_dataset ADD (type VARCHAR(30));
ALTER TABLE weixuan_report_dataset ADD (description VARCHAR(500));
ALTER TABLE weixuan_report_dataset ADD (sql_text CLOB);
ALTER TABLE weixuan_report_dataset ADD (api_url VARCHAR(1000));
ALTER TABLE weixuan_report_dataset ADD (api_method VARCHAR(20));
ALTER TABLE weixuan_report_dataset ADD (content_type VARCHAR(200));
ALTER TABLE weixuan_report_dataset ADD (json_path VARCHAR(200));
ALTER TABLE weixuan_report_dataset ADD (fields_json CLOB);
ALTER TABLE weixuan_report_dataset ADD (created_by VARCHAR(100));
ALTER TABLE weixuan_report_dataset ADD (created_at VARCHAR(30));
ALTER TABLE weixuan_report_dataset ADD (updated_by VARCHAR(100));
ALTER TABLE weixuan_report_dataset ADD (updated_at VARCHAR(30));

-- 旧字段迁移（如旧表存在 update_time）
-- UPDATE weixuan_report_def SET updated_at = update_time WHERE updated_at IS NULL AND update_time IS NOT NULL;
-- UPDATE weixuan_report_datasource SET updated_at = update_time WHERE updated_at IS NULL AND update_time IS NOT NULL;
-- UPDATE weixuan_report_dataset SET updated_at = update_time WHERE updated_at IS NULL AND update_time IS NOT NULL;
