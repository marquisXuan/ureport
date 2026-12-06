-- 薇轩报表 · Oracle / 达梦 DM 升级脚本
-- 用于给旧版报表表补列；已经存在的列会报错，请按需注释后再执行。
-- 表前缀：weixuan_report_

ALTER TABLE weixuan_report_def ADD (display_name VARCHAR(200));
ALTER TABLE weixuan_report_def ADD (description VARCHAR(500));
ALTER TABLE weixuan_report_def ADD (category_id VARCHAR(64));
ALTER TABLE weixuan_report_def ADD (report_type VARCHAR(20) DEFAULT 'custom');
ALTER TABLE weixuan_report_def ADD (status VARCHAR(20) DEFAULT 'draft');
ALTER TABLE weixuan_report_def ADD (version INT DEFAULT 1);
ALTER TABLE weixuan_report_def ADD (created_by VARCHAR(100));
-- 列名统一：created_at → create_time（已按含 created_at 的脚本建过表执行；
-- 老库从无该列则执行下面注释掉的补列）
ALTER TABLE weixuan_report_def RENAME COLUMN created_at TO create_time;
-- ALTER TABLE weixuan_report_def ADD (create_time VARCHAR(30));
ALTER TABLE weixuan_report_def ADD (updated_by VARCHAR(100));
-- 列名统一：updated_at → update_time（已按含 updated_at 的脚本建过表的库执行；
-- 老库本身已有 update_time，可跳过这三句）
ALTER TABLE weixuan_report_def RENAME COLUMN updated_at TO update_time;

ALTER TABLE weixuan_report_datasource ADD (display_name VARCHAR(200));
ALTER TABLE weixuan_report_datasource ADD (type VARCHAR(30));
ALTER TABLE weixuan_report_datasource ADD (description VARCHAR(500));
ALTER TABLE weixuan_report_datasource ADD (url VARCHAR(1000));
ALTER TABLE weixuan_report_datasource ADD (driver VARCHAR(200));
ALTER TABLE weixuan_report_datasource ADD (username VARCHAR(200));
ALTER TABLE weixuan_report_datasource ADD (password_enc CLOB);
ALTER TABLE weixuan_report_datasource ADD (enabled NUMBER(1) DEFAULT 1);
ALTER TABLE weixuan_report_datasource ADD (created_by VARCHAR(100));
ALTER TABLE weixuan_report_datasource RENAME COLUMN created_at TO create_time;
-- ALTER TABLE weixuan_report_datasource ADD (create_time VARCHAR(30));
ALTER TABLE weixuan_report_datasource ADD (updated_by VARCHAR(100));
ALTER TABLE weixuan_report_datasource RENAME COLUMN updated_at TO update_time;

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
ALTER TABLE weixuan_report_dataset RENAME COLUMN created_at TO create_time;
-- ALTER TABLE weixuan_report_dataset ADD (create_time VARCHAR(30));
ALTER TABLE weixuan_report_dataset ADD (updated_by VARCHAR(100));
ALTER TABLE weixuan_report_dataset RENAME COLUMN updated_at TO update_time;

-- 列已在上方重命名，无需再迁移值
-- 用户表列名统一（如已存在 weixuan_report_user 表）
ALTER TABLE weixuan_report_user RENAME COLUMN created_at TO create_time;
ALTER TABLE weixuan_report_user RENAME COLUMN updated_at TO update_time;

-- 其余表列名统一（不存在的表跳过）
ALTER TABLE weixuan_report_version RENAME COLUMN created_at TO create_time;
ALTER TABLE weixuan_report_log RENAME COLUMN created_at TO create_time;
ALTER TABLE weixuan_report_bind RENAME COLUMN created_at TO create_time;
ALTER TABLE weixuan_report_role RENAME COLUMN created_at TO create_time;
ALTER TABLE weixuan_report_category RENAME COLUMN created_at TO create_time;

-- 档案字典（密级 / 保密期限 / 保管期限）。表已存在时本句会报错，可跳过
CREATE TABLE weixuan_report_dict (
  id VARCHAR(64) PRIMARY KEY,
  name VARCHAR(200) NOT NULL,
  config CLOB,
  update_time VARCHAR(30)
);
