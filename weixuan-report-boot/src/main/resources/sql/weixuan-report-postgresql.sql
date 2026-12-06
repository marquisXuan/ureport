-- 薇轩报表 · PostgreSQL / 瀚高 HighGo 建表脚本
-- 瀚高使用 hgdb-pgjdbc 时驱动类与 URL 仍是 org.postgresql.Driver / jdbc:postgresql://
-- 手工执行；应用默认不会自动建表。表前缀：weixuan_report_

CREATE TABLE IF NOT EXISTS weixuan_report_def (
  name VARCHAR(500) PRIMARY KEY,
  display_name VARCHAR(200),
  description VARCHAR(500),
  category_id VARCHAR(64),
  report_type VARCHAR(20) DEFAULT 'custom',
  status VARCHAR(20) DEFAULT 'draft',
  version INT DEFAULT 1,
  content TEXT,
  created_by VARCHAR(100),
  create_time VARCHAR(30),
  updated_by VARCHAR(100),
  update_time VARCHAR(30)
);

CREATE TABLE IF NOT EXISTS weixuan_report_version (
  id VARCHAR(64) PRIMARY KEY,
  report_name VARCHAR(500) NOT NULL,
  version INT NOT NULL,
  content TEXT,
  change_note VARCHAR(500),
  created_by VARCHAR(100),
  create_time VARCHAR(30)
);

CREATE TABLE IF NOT EXISTS weixuan_report_datasource (
  id VARCHAR(64) PRIMARY KEY,
  name VARCHAR(200) NOT NULL,
  display_name VARCHAR(200),
  type VARCHAR(30),
  description VARCHAR(500),
  url VARCHAR(1000),
  driver VARCHAR(200),
  username VARCHAR(200),
  password_enc TEXT,
  enabled BOOLEAN DEFAULT TRUE,
  config TEXT,
  created_by VARCHAR(100),
  create_time VARCHAR(30),
  updated_by VARCHAR(100),
  update_time VARCHAR(30)
);

CREATE TABLE IF NOT EXISTS weixuan_report_dataset (
  id VARCHAR(64) PRIMARY KEY,
  name VARCHAR(200) NOT NULL,
  display_name VARCHAR(200),
  datasource_id VARCHAR(64),
  type VARCHAR(30),
  description VARCHAR(500),
  sql_text TEXT,
  api_url VARCHAR(1000),
  api_method VARCHAR(20),
  content_type VARCHAR(200),
  json_path VARCHAR(200),
  fields_json TEXT,
  config TEXT,
  created_by VARCHAR(100),
  create_time VARCHAR(30),
  updated_by VARCHAR(100),
  update_time VARCHAR(30)
);

CREATE TABLE IF NOT EXISTS weixuan_report_bind (
  report_name VARCHAR(500) NOT NULL,
  dataset_id VARCHAR(64) NOT NULL,
  scope VARCHAR(20) DEFAULT 'global',
  create_time VARCHAR(30),
  PRIMARY KEY (report_name, dataset_id)
);

CREATE TABLE IF NOT EXISTS weixuan_report_log (
  id VARCHAR(64) PRIMARY KEY,
  entity_type VARCHAR(50),
  entity_id VARCHAR(500),
  action VARCHAR(50),
  detail TEXT,
  operator VARCHAR(100),
  create_time VARCHAR(30)
);

CREATE TABLE IF NOT EXISTS weixuan_report_user (
  id VARCHAR(64) PRIMARY KEY,
  username VARCHAR(100) NOT NULL UNIQUE,
  display_name VARCHAR(100),
  password_enc TEXT,
  email VARCHAR(200),
  status VARCHAR(20) DEFAULT 'active',
  create_time VARCHAR(30),
  update_time VARCHAR(30)
);

CREATE TABLE IF NOT EXISTS weixuan_report_role (
  id VARCHAR(64) PRIMARY KEY,
  code VARCHAR(100) NOT NULL UNIQUE,
  name VARCHAR(100),
  description VARCHAR(500),
  create_time VARCHAR(30)
);

CREATE TABLE IF NOT EXISTS weixuan_report_user_role (
  user_id VARCHAR(64) NOT NULL,
  role_id VARCHAR(64) NOT NULL,
  PRIMARY KEY (user_id, role_id)
);

CREATE TABLE IF NOT EXISTS weixuan_report_category (
  id VARCHAR(64) PRIMARY KEY,
  name VARCHAR(200) NOT NULL,
  parent_id VARCHAR(64),
  sort_no INT DEFAULT 0,
  create_time VARCHAR(30)
);

CREATE TABLE IF NOT EXISTS weixuan_report_tag (
  report_name VARCHAR(500) NOT NULL,
  tag VARCHAR(100) NOT NULL,
  PRIMARY KEY (report_name, tag)
);

-- 档案字典：密级 / 保密期限 / 保管期限。config 存整条 JSON
CREATE TABLE IF NOT EXISTS weixuan_report_dict (
  id VARCHAR(64) PRIMARY KEY,
  name VARCHAR(200) NOT NULL,
  config TEXT,
  update_time VARCHAR(30)
);
