-- 微轩报表 · PostgreSQL / 瀚高 HighGo 升级脚本
-- 用于给旧版报表表补列；已经存在的列会报错，请按需注释后再执行。
-- 表前缀：weixuan_report_

ALTER TABLE weixuan_report_def ADD COLUMN display_name VARCHAR(200);
ALTER TABLE weixuan_report_def ADD COLUMN description VARCHAR(500);
ALTER TABLE weixuan_report_def ADD COLUMN category_id VARCHAR(64);
ALTER TABLE weixuan_report_def ADD COLUMN report_type VARCHAR(20) DEFAULT 'custom';
ALTER TABLE weixuan_report_def ADD COLUMN status VARCHAR(20) DEFAULT 'draft';
ALTER TABLE weixuan_report_def ADD COLUMN version INT DEFAULT 1;
ALTER TABLE weixuan_report_def ADD COLUMN created_by VARCHAR(100);
ALTER TABLE weixuan_report_def ADD COLUMN created_at VARCHAR(30);
ALTER TABLE weixuan_report_def ADD COLUMN updated_by VARCHAR(100);
ALTER TABLE weixuan_report_def ADD COLUMN updated_at VARCHAR(30);

ALTER TABLE weixuan_report_datasource ADD COLUMN display_name VARCHAR(200);
ALTER TABLE weixuan_report_datasource ADD COLUMN type VARCHAR(30);
ALTER TABLE weixuan_report_datasource ADD COLUMN description VARCHAR(500);
ALTER TABLE weixuan_report_datasource ADD COLUMN url VARCHAR(1000);
ALTER TABLE weixuan_report_datasource ADD COLUMN driver VARCHAR(200);
ALTER TABLE weixuan_report_datasource ADD COLUMN username VARCHAR(200);
ALTER TABLE weixuan_report_datasource ADD COLUMN password_enc TEXT;
ALTER TABLE weixuan_report_datasource ADD COLUMN enabled BOOLEAN DEFAULT TRUE;
ALTER TABLE weixuan_report_datasource ADD COLUMN created_by VARCHAR(100);
ALTER TABLE weixuan_report_datasource ADD COLUMN created_at VARCHAR(30);
ALTER TABLE weixuan_report_datasource ADD COLUMN updated_by VARCHAR(100);
ALTER TABLE weixuan_report_datasource ADD COLUMN updated_at VARCHAR(30);

ALTER TABLE weixuan_report_dataset ADD COLUMN display_name VARCHAR(200);
ALTER TABLE weixuan_report_dataset ADD COLUMN type VARCHAR(30);
ALTER TABLE weixuan_report_dataset ADD COLUMN description VARCHAR(500);
ALTER TABLE weixuan_report_dataset ADD COLUMN sql_text TEXT;
ALTER TABLE weixuan_report_dataset ADD COLUMN api_url VARCHAR(1000);
ALTER TABLE weixuan_report_dataset ADD COLUMN api_method VARCHAR(20);
ALTER TABLE weixuan_report_dataset ADD COLUMN content_type VARCHAR(200);
ALTER TABLE weixuan_report_dataset ADD COLUMN json_path VARCHAR(200);
ALTER TABLE weixuan_report_dataset ADD COLUMN fields_json TEXT;
ALTER TABLE weixuan_report_dataset ADD COLUMN created_by VARCHAR(100);
ALTER TABLE weixuan_report_dataset ADD COLUMN created_at VARCHAR(30);
ALTER TABLE weixuan_report_dataset ADD COLUMN updated_by VARCHAR(100);
ALTER TABLE weixuan_report_dataset ADD COLUMN updated_at VARCHAR(30);

-- 旧字段迁移（如旧表存在 update_time）
-- UPDATE weixuan_report_def SET updated_at = update_time WHERE updated_at IS NULL AND update_time IS NOT NULL;
-- UPDATE weixuan_report_datasource SET updated_at = update_time WHERE updated_at IS NULL AND update_time IS NOT NULL;
-- UPDATE weixuan_report_dataset SET updated_at = update_time WHERE updated_at IS NULL AND update_time IS NOT NULL;
