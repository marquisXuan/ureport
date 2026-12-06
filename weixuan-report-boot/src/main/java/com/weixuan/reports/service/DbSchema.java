package com.weixuan.reports.service;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 报表表结构管理：12 张表（前缀 weixuan_report_）+ 方言适配 + 可选平滑升级。
 * 默认手工建表（weixuan.schema.auto-create=false），启动时只做缺表自检；
 * 开启 auto-create 时才幂等补表/补列。
 */
@Component
public class DbSchema {

    private static final Logger LOG = LoggerFactory.getLogger(DbSchema.class);

    @Autowired
    @org.springframework.beans.factory.annotation.Qualifier("weixuanJdbcTemplate")
    private JdbcTemplate jdbc;

    @org.springframework.beans.factory.annotation.Value("${weixuan.dialect:}")
    private String dialectOverride;

    /** 默认关闭自动建表：报表表由 DBA 手工执行 sql/weixuan-report-*.sql 创建 */
    @org.springframework.beans.factory.annotation.Value("${weixuan.schema.auto-create:false}")
    private boolean autoCreate;

    private String dialect = "h2";

    public void init() {
        dialect = org.springframework.util.StringUtils.hasText(dialectOverride)
                ? normalize(dialectOverride) : detectDialect();
        if (autoCreate) {
            createAllTables();
            upgradeExistingTables();
        } else {
            ensureTablesExist();
        }
    }

    /** 手工建表模式下启动自检，缺失表时给出明确提示 */
    private void ensureTablesExist() {
        Set<String> existing = new HashSet<String>();
        for (String name : listTables()) existing.add(name.toLowerCase());
        List<String> missing = new ArrayList<String>();
        boolean dictMissing = false;
        for (String name : ddl().keySet()) {
            if (existing.contains(name.toLowerCase())) continue;
            // 字典表后加，旧库未执行升级脚本时先用本地文件，不挡住报表启动
            if ("weixuan_report_dict".equals(name)) {
                dictMissing = true;
            } else {
                missing.add(name);
            }
        }
        if (dictMissing) {
            LOG.warn("未找到字典表 weixuan_report_dict，字典配置将写入 weixuan-meta/dicts.json。"
                    + "执行 sql/weixuan-report-upgrade-<数据库>.sql 末尾的建表语句后即可入库。");
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                    "报表表未创建：" + missing
                    + "。请按数据库类型手工执行 sql/weixuan-report-<数据库>.sql，"
                    + "或设置 weixuan.schema.auto-create=true 开启自动建表。");
        }
    }

    /** 统一方言名：mysql / postgres / highgo / oracle / dm / h2 */
    private String normalize(String name) {
        if (name == null) return "h2";
        String n = name.toLowerCase().trim();
        if (n.contains("mysql") || n.contains("mariadb")) return "mysql";
        if (n.contains("highgo") || n.contains("hgdb")) return "highgo";
        if (n.contains("postgres")) return "postgres";
        if (n.equals("dm") || n.contains("dameng") || n.contains("dm database")) return "dm";
        if (n.contains("oracle")) return "oracle";
        if (n.contains("h2")) return "h2";
        return "h2";
    }

    private String detectDialect() {
        try {
            Connection conn = jdbc.getDataSource().getConnection();
            try {
                return normalize(conn.getMetaData().getDatabaseProductName());
            } finally { conn.close(); }
        } catch (Exception e) { return "h2"; }
    }

    private boolean oracleFamily() {
        return "oracle".equals(dialect) || "dm".equals(dialect);
    }

    public String textType() {
        if ("mysql".equals(dialect)) return "LONGTEXT";
        if ("postgres".equals(dialect) || "highgo".equals(dialect)) return "TEXT";
        if ("oracle".equals(dialect) || "dm".equals(dialect)) return "CLOB";
        return "CLOB";
    }

    private String boolType() {
        return oracleFamily() ? "NUMBER(1) DEFAULT 1" : "BOOLEAN DEFAULT TRUE";
    }
    private String idType() { return "VARCHAR(64)"; }
    private String tsType() { return "VARCHAR(30)"; }

    private Map<String, String> ddl() {
        String t = textType(), id = idType(), ts = tsType();
        Map<String, String> m = new LinkedHashMap<String, String>();

        // 1. 报表主表（name 唯一，兼容旧表以 name 为主键）
        m.put("weixuan_report_def", "CREATE TABLE IF NOT EXISTS weixuan_report_def ("
                + "name VARCHAR(500) PRIMARY KEY, "
                + "display_name VARCHAR(200), "
                + "description VARCHAR(500), "
                + "category_id " + id + ", "
                + "report_type VARCHAR(20) DEFAULT 'custom', "
                + "status VARCHAR(20) DEFAULT 'draft', "
                + "version INT DEFAULT 1, "
                + "content " + t + ", "
                + "created_by VARCHAR(100), "
                + "create_time " + ts + ", "
                + "updated_by VARCHAR(100), "
                + "update_time " + ts + ")");
        // 2. 报表版本历史
        m.put("weixuan_report_version", "CREATE TABLE IF NOT EXISTS weixuan_report_version ("
                + "id " + id + " PRIMARY KEY, "
                + "report_name VARCHAR(500) NOT NULL, "
                + "version INT NOT NULL, "
                + "content " + t + ", "
                + "change_note VARCHAR(500), "
                + "created_by VARCHAR(100), "
                + "create_time " + ts + ")");
        // 3. 数据源
        m.put("weixuan_report_datasource", "CREATE TABLE IF NOT EXISTS weixuan_report_datasource ("
                + "id " + id + " PRIMARY KEY, "
                + "name VARCHAR(200) NOT NULL, "
                + "display_name VARCHAR(200), "
                + "type VARCHAR(30), "
                + "description VARCHAR(500), "
                + "url VARCHAR(1000), "
                + "driver VARCHAR(200), "
                + "username VARCHAR(200), "
                + "password_enc " + t + ", "
                + "enabled " + boolType() + ", "
                + "config " + t + ", "
                + "created_by VARCHAR(100), "
                + "create_time " + ts + ", "
                + "updated_by VARCHAR(100), "
                + "update_time " + ts + ")");
        // 4. 数据集
        m.put("weixuan_report_dataset", "CREATE TABLE IF NOT EXISTS weixuan_report_dataset ("
                + "id " + id + " PRIMARY KEY, "
                + "name VARCHAR(200) NOT NULL, "
                + "display_name VARCHAR(200), "
                + "datasource_id " + id + ", "
                + "type VARCHAR(30), "
                + "description VARCHAR(500), "
                + "sql_text " + t + ", "
                + "api_url VARCHAR(1000), "
                + "api_method VARCHAR(20), "
                + "content_type VARCHAR(200), "
                + "json_path VARCHAR(200), "
                + "fields_json " + t + ", "
                + "config " + t + ", "
                + "created_by VARCHAR(100), "
                + "create_time " + ts + ", "
                + "updated_by VARCHAR(100), "
                + "update_time " + ts + ")");
        // 4b. 档案字典（密级 / 保密期限 / 保管期限），config 存整条 JSON
        m.put("weixuan_report_dict", "CREATE TABLE IF NOT EXISTS weixuan_report_dict ("
                + "id " + id + " PRIMARY KEY, "
                + "name VARCHAR(200) NOT NULL, "
                + "config " + t + ", "
                + "update_time " + ts + ")");
        // 5. 报表-数据集关联
        m.put("weixuan_report_bind", "CREATE TABLE IF NOT EXISTS weixuan_report_bind ("
                + "report_name VARCHAR(500) NOT NULL, "
                + "dataset_id " + id + " NOT NULL, "
                + "scope VARCHAR(20) DEFAULT 'global', "
                + "create_time " + ts + ", "
                + "PRIMARY KEY (report_name, dataset_id))");
        // 6. 操作日志
        m.put("weixuan_report_log", "CREATE TABLE IF NOT EXISTS weixuan_report_log ("
                + "id " + id + " PRIMARY KEY, "
                + "entity_type VARCHAR(50), "
                + "entity_id VARCHAR(500), "
                + "action VARCHAR(50), "
                + "detail " + t + ", "
                + "operator VARCHAR(100), "
                + "create_time " + ts + ")");
        // 7. 用户
        m.put("weixuan_report_user", "CREATE TABLE IF NOT EXISTS weixuan_report_user ("
                + "id " + id + " PRIMARY KEY, "
                + "username VARCHAR(100) NOT NULL UNIQUE, "
                + "display_name VARCHAR(100), "
                + "password_enc " + t + ", "
                + "email VARCHAR(200), "
                + "status VARCHAR(20) DEFAULT 'active', "
                + "create_time " + ts + ", "
                + "update_time " + ts + ")");
        // 8. 角色
        m.put("weixuan_report_role", "CREATE TABLE IF NOT EXISTS weixuan_report_role ("
                + "id " + id + " PRIMARY KEY, "
                + "code VARCHAR(100) NOT NULL UNIQUE, "
                + "name VARCHAR(100), "
                + "description VARCHAR(500), "
                + "create_time " + ts + ")");
        // 9. 用户-角色
        m.put("weixuan_report_user_role", "CREATE TABLE IF NOT EXISTS weixuan_report_user_role ("
                + "user_id " + id + " NOT NULL, "
                + "role_id " + id + " NOT NULL, "
                + "PRIMARY KEY (user_id, role_id))");
        // 10. 分类
        m.put("weixuan_report_category", "CREATE TABLE IF NOT EXISTS weixuan_report_category ("
                + "id " + id + " PRIMARY KEY, "
                + "name VARCHAR(200) NOT NULL, "
                + "parent_id " + id + ", "
                + "sort_no INT DEFAULT 0, "
                + "create_time " + ts + ")");
        // 11. 报表-标签（标签用文本存，关联表便于检索）
        m.put("weixuan_report_tag", "CREATE TABLE IF NOT EXISTS weixuan_report_tag ("
                + "report_name VARCHAR(500) NOT NULL, "
                + "tag VARCHAR(100) NOT NULL, "
                + "PRIMARY KEY (report_name, tag))");
        return m;
    }

    private void createAllTables() {
        for (Map.Entry<String, String> e : ddl().entrySet()) {
            String sql = e.getValue();
            // Oracle / 达梦不支持 CREATE TABLE IF NOT EXISTS，靠 execute() 吞掉"表已存在"错误
            if (oracleFamily()) sql = sql.replace("CREATE TABLE IF NOT EXISTS ", "CREATE TABLE ");
            execute(sql);
        }
    }

    /** 平滑升级：旧表只有部分列，逐列补齐（幂等） */
    private void upgradeExistingTables() {
        String t = textType(), ts = tsType();
        addColumnIfMissing("weixuan_report_def", "display_name", "VARCHAR(200)");
        addColumnIfMissing("weixuan_report_def", "description", "VARCHAR(500)");
        addColumnIfMissing("weixuan_report_def", "category_id", idType());
        addColumnIfMissing("weixuan_report_def", "report_type", "VARCHAR(20) DEFAULT 'custom'");
        addColumnIfMissing("weixuan_report_def", "status", "VARCHAR(20) DEFAULT 'draft'");
        addColumnIfMissing("weixuan_report_def", "version", "INT DEFAULT 1");
        addColumnIfMissing("weixuan_report_def", "created_by", "VARCHAR(100)");
        renameColumnIfExists("weixuan_report_def", "created_at", "create_time");
        addColumnIfMissing("weixuan_report_def", "create_time", ts);
        addColumnIfMissing("weixuan_report_def", "updated_by", "VARCHAR(100)");
        renameColumnIfExists("weixuan_report_def", "updated_at", "update_time");
        addColumnIfMissing("weixuan_report_def", "update_time", ts);

        addColumnIfMissing("weixuan_report_datasource", "display_name", "VARCHAR(200)");
        addColumnIfMissing("weixuan_report_datasource", "type", "VARCHAR(30)");
        addColumnIfMissing("weixuan_report_datasource", "description", "VARCHAR(500)");
        addColumnIfMissing("weixuan_report_datasource", "url", "VARCHAR(1000)");
        addColumnIfMissing("weixuan_report_datasource", "driver", "VARCHAR(200)");
        addColumnIfMissing("weixuan_report_datasource", "username", "VARCHAR(200)");
        addColumnIfMissing("weixuan_report_datasource", "password_enc", t);
        addColumnIfMissing("weixuan_report_datasource", "enabled", boolType());
        addColumnIfMissing("weixuan_report_datasource", "created_by", "VARCHAR(100)");
        renameColumnIfExists("weixuan_report_datasource", "created_at", "create_time");
        addColumnIfMissing("weixuan_report_datasource", "create_time", ts);
        addColumnIfMissing("weixuan_report_datasource", "updated_by", "VARCHAR(100)");
        renameColumnIfExists("weixuan_report_datasource", "updated_at", "update_time");
        addColumnIfMissing("weixuan_report_datasource", "update_time", ts);

        addColumnIfMissing("weixuan_report_dataset", "display_name", "VARCHAR(200)");
        addColumnIfMissing("weixuan_report_dataset", "type", "VARCHAR(30)");
        addColumnIfMissing("weixuan_report_dataset", "description", "VARCHAR(500)");
        addColumnIfMissing("weixuan_report_dataset", "sql_text", t);
        addColumnIfMissing("weixuan_report_dataset", "api_url", "VARCHAR(1000)");
        addColumnIfMissing("weixuan_report_dataset", "api_method", "VARCHAR(20)");
        addColumnIfMissing("weixuan_report_dataset", "content_type", "VARCHAR(200)");
        addColumnIfMissing("weixuan_report_dataset", "json_path", "VARCHAR(200)");
        addColumnIfMissing("weixuan_report_dataset", "fields_json", t);
        addColumnIfMissing("weixuan_report_dataset", "created_by", "VARCHAR(100)");
        renameColumnIfExists("weixuan_report_dataset", "created_at", "create_time");
        addColumnIfMissing("weixuan_report_dataset", "create_time", ts);
        addColumnIfMissing("weixuan_report_dataset", "updated_by", "VARCHAR(100)");
        renameColumnIfExists("weixuan_report_dataset", "updated_at", "update_time");
        addColumnIfMissing("weixuan_report_dataset", "update_time", ts);
        // 存量库统一列名：created_at → create_time / updated_at → update_time
        renameColumnIfExists("weixuan_report_user", "created_at", "create_time");
        addColumnIfMissing("weixuan_report_user", "create_time", ts);
        renameColumnIfExists("weixuan_report_user", "updated_at", "update_time");
        addColumnIfMissing("weixuan_report_user", "update_time", ts);
        renameColumnIfExists("weixuan_report_version", "created_at", "create_time");
        addColumnIfMissing("weixuan_report_version", "create_time", ts);
        renameColumnIfExists("weixuan_report_log", "created_at", "create_time");
        addColumnIfMissing("weixuan_report_log", "create_time", ts);
        renameColumnIfExists("weixuan_report_bind", "created_at", "create_time");
        addColumnIfMissing("weixuan_report_bind", "create_time", ts);
        renameColumnIfExists("weixuan_report_role", "created_at", "create_time");
        addColumnIfMissing("weixuan_report_role", "create_time", ts);
        renameColumnIfExists("weixuan_report_category", "created_at", "create_time");
        addColumnIfMissing("weixuan_report_category", "create_time", ts);
    }

    private Set<String> columnsOf(String table) {
        Set<String> set = new HashSet<String>();
        Connection conn = null;
        try {
            conn = jdbc.getDataSource().getConnection();
            // PostgreSQL/瀚高/MySQL 表名通常是小写，Oracle/达梦是大写，两边都查一次
            String[] patterns = { table.toUpperCase(), table.toLowerCase() };
            for (String pattern : patterns) {
                ResultSet rs = null;
                try {
                    rs = conn.getMetaData().getColumns(null, null, pattern, null);
                    while (rs.next()) set.add(rs.getString("COLUMN_NAME").toLowerCase());
                } finally {
                    if (rs != null) try { rs.close(); } catch (Exception ignore) {}
                }
            }
        } catch (Exception e) { /* ignore */ }
        finally { if (conn != null) try { conn.close(); } catch (Exception ignore) {} }
        return set;
    }

    private void addColumnIfMissing(String table, String column, String type) {
        try {
            if (columnsOf(table).contains(column.toLowerCase())) return;
            String sql = oracleFamily()
                    ? "ALTER TABLE " + table + " ADD (" + column + " " + type + ")"
                    : "ALTER TABLE " + table + " ADD COLUMN " + column + " " + type;
            execute(sql);
        } catch (Exception e) { /* 某些库不支持 IF NOT EXISTS，忽略已存在错误 */ }
    }

    /** 存量库列名迁移：updated_at → update_time（已存在新列时跳过） */
    private void renameColumnIfExists(String table, String from, String to) {
        try {
            Set<String> cols = columnsOf(table);
            if (!cols.contains(from.toLowerCase()) || cols.contains(to.toLowerCase())) return;
            execute("ALTER TABLE " + table + " RENAME COLUMN " + from + " TO " + to);
        } catch (Exception e) { /* 不支持 RENAME COLUMN 的库忽略，后续 addColumnIfMissing 兜底 */ }
    }

    private void execute(String sql) {
        Connection conn = null;
        try {
            conn = jdbc.getDataSource().getConnection();
            Statement st = conn.createStatement();
            try { st.execute(sql); } finally { st.close(); }
        } catch (Exception e) {
            String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
            if (msg.contains("already exists") || msg.contains("already used")
                    || msg.contains("duplicate column") || msg.contains("已存在")) return;
            throw new RuntimeException("DDL 执行失败: " + sql + " -> " + e.getMessage(), e);
        } finally {
            if (conn != null) try { conn.close(); } catch (Exception ignore) {}
        }
    }

    public List<String> listTables() {
        List<String> out = new ArrayList<String>();
        Connection conn = null;
        try {
            conn = jdbc.getDataSource().getConnection();
            String[] patterns = { "WEIXUAN_REPORT_%", "weixuan_report_%" };
            for (String pattern : patterns) {
                ResultSet rs = null;
                try {
                    rs = conn.getMetaData().getTables(null, null, pattern, null);
                    while (rs.next()) {
                        String name = rs.getString("TABLE_NAME");
                        if (name != null && !out.contains(name)) out.add(name);
                    }
                } finally {
                    if (rs != null) try { rs.close(); } catch (Exception ignore) {}
                }
            }
        } catch (Exception e) { /* ignore */ }
        finally { if (conn != null) try { conn.close(); } catch (Exception ignore) {} }
        return out;
    }

    public String getDialect() { return dialect; }
}
