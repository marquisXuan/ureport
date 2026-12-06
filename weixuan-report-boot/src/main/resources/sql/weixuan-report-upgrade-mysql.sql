-- 薇轩报表 · MySQL 升级脚本
-- 用于给旧版报表表补列；已经存在的列会报错，请按需注释后再执行。
-- 表前缀：weixuan_report_

ALTER TABLE weixuan_report_def ADD COLUMN display_name VARCHAR(200);
ALTER TABLE weixuan_report_def ADD COLUMN description VARCHAR(500);
ALTER TABLE weixuan_report_def ADD COLUMN category_id VARCHAR(64);
ALTER TABLE weixuan_report_def ADD COLUMN report_type VARCHAR(20) DEFAULT 'custom';
ALTER TABLE weixuan_report_def ADD COLUMN status VARCHAR(20) DEFAULT 'draft';
ALTER TABLE weixuan_report_def ADD COLUMN version INT DEFAULT 1;
ALTER TABLE weixuan_report_def ADD COLUMN created_by VARCHAR(100);
-- 列名统一：created_at → create_time（MySQL 8.0+；已按含 created_at 的脚本建过表执行；
-- 老库从无该列则执行下面注释掉的补列）
ALTER TABLE weixuan_report_def RENAME COLUMN created_at TO create_time;
-- ALTER TABLE weixuan_report_def ADD COLUMN create_time VARCHAR(30);
ALTER TABLE weixuan_report_def ADD COLUMN updated_by VARCHAR(100);
-- 列名统一：updated_at → update_time（MySQL 8.0+；已按含 updated_at 的脚本建过表的库执行；
-- 老库本身已有 update_time，可跳过这三句）
ALTER TABLE weixuan_report_def RENAME COLUMN updated_at TO update_time;

ALTER TABLE weixuan_report_datasource ADD COLUMN display_name VARCHAR(200);
ALTER TABLE weixuan_report_datasource ADD COLUMN type VARCHAR(30);
ALTER TABLE weixuan_report_datasource ADD COLUMN description VARCHAR(500);
ALTER TABLE weixuan_report_datasource ADD COLUMN url VARCHAR(1000);
ALTER TABLE weixuan_report_datasource ADD COLUMN driver VARCHAR(200);
ALTER TABLE weixuan_report_datasource ADD COLUMN username VARCHAR(200);
ALTER TABLE weixuan_report_datasource ADD COLUMN password_enc LONGTEXT;
ALTER TABLE weixuan_report_datasource ADD COLUMN enabled BOOLEAN DEFAULT TRUE;
ALTER TABLE weixuan_report_datasource ADD COLUMN created_by VARCHAR(100);
ALTER TABLE weixuan_report_datasource RENAME COLUMN created_at TO create_time;
-- ALTER TABLE weixuan_report_datasource ADD COLUMN create_time VARCHAR(30);
ALTER TABLE weixuan_report_datasource ADD COLUMN updated_by VARCHAR(100);
ALTER TABLE weixuan_report_datasource RENAME COLUMN updated_at TO update_time;

ALTER TABLE weixuan_report_dataset ADD COLUMN display_name VARCHAR(200);
ALTER TABLE weixuan_report_dataset ADD COLUMN type VARCHAR(30);
ALTER TABLE weixuan_report_dataset ADD COLUMN description VARCHAR(500);
ALTER TABLE weixuan_report_dataset ADD COLUMN sql_text LONGTEXT;
ALTER TABLE weixuan_report_dataset ADD COLUMN api_url VARCHAR(1000);
ALTER TABLE weixuan_report_dataset ADD COLUMN api_method VARCHAR(20);
ALTER TABLE weixuan_report_dataset ADD COLUMN content_type VARCHAR(200);
ALTER TABLE weixuan_report_dataset ADD COLUMN json_path VARCHAR(200);
ALTER TABLE weixuan_report_dataset ADD COLUMN fields_json LONGTEXT;
ALTER TABLE weixuan_report_dataset ADD COLUMN created_by VARCHAR(100);
ALTER TABLE weixuan_report_dataset RENAME COLUMN created_at TO create_time;
-- ALTER TABLE weixuan_report_dataset ADD COLUMN create_time VARCHAR(30);
ALTER TABLE weixuan_report_dataset ADD COLUMN updated_by VARCHAR(100);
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

-- 档案字典（密级 / 保密期限 / 保管期限）。已存在则跳过
CREATE TABLE IF NOT EXISTS weixuan_report_dict (
  id VARCHAR(64) PRIMARY KEY,
  name VARCHAR(200) NOT NULL,
  config LONGTEXT,
  update_time VARCHAR(30)
);
