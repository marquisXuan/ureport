package com.weixuan.reports.service;

import java.io.File;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.annotation.PostConstruct;

import org.codehaus.jackson.map.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 数据库存储层：报表 / 数据源 / 数据集统一入库。
 * 自动识别数据库方言（H2 / MySQL / PostgreSQL / 瀚高 / 达梦）；
 * 默认不自动建表，需手工执行 sql/weixuan-report-*.sql，首次启动从旧文件迁移数据。
 *
 * @author weixuan
 */
@Service
public class DbStoreService {

    @Autowired
    @org.springframework.beans.factory.annotation.Qualifier("weixuanJdbcTemplate")
    private JdbcTemplate jdbc;

    @Autowired
    private DbSchema schema;

    private final ObjectMapper mapper = new ObjectMapper();
    private String dialect = "h2";

    @PostConstruct
    public void init() {
        schema.init();                 // 完整 11 张表 + 平滑升级
        dialect = schema.getDialect();
        migrateFromFiles();
    }

    // ==================== 方言识别与建表 ====================

    private String detectDialect() {
        try {
            Connection conn = jdbc.getDataSource().getConnection();
            try {
                DatabaseMetaData md = conn.getMetaData();
                String name = md.getDatabaseProductName().toLowerCase();
                if (name.contains("mysql")) return "mysql";
                if (name.contains("postgres")) return "postgres";
                if (name.contains("oracle")) return "oracle";
                if (name.contains("h2")) return "h2";
                return "h2";
            } finally { conn.close(); }
        } catch (Exception e) {
            return "h2";
        }
    }

    /** 大文本字段类型 */
    private String textType() {
        if ("mysql".equals(dialect)) return "LONGTEXT";
        if ("postgres".equals(dialect) || "highgo".equals(dialect)) return "TEXT";
        if ("oracle".equals(dialect) || "dm".equals(dialect)) return "CLOB";
        return "CLOB"; // H2
    }

    private void createTables() {
        String t = textType();
        // 报表表：name 唯一，content 存报表 XML
        execute("CREATE TABLE IF NOT EXISTS weixuan_report_def ("
                + "name VARCHAR(500) PRIMARY KEY, "
                + "content " + t + ", "
                + "update_time VARCHAR(30))");
        // 元数据表：id 主键，name 类型，config 存整条 JSON（保持前端结构不变）
        execute("CREATE TABLE IF NOT EXISTS weixuan_report_datasource ("
                + "id VARCHAR(100) PRIMARY KEY, "
                + "name VARCHAR(200), "
                + "config " + t + ", "
                + "update_time VARCHAR(30))");
        execute("CREATE TABLE IF NOT EXISTS weixuan_report_dataset ("
                + "id VARCHAR(100) PRIMARY KEY, "
                + "name VARCHAR(200), "
                + "datasource_id VARCHAR(100), "
                + "config " + t + ", "
                + "update_time VARCHAR(30))");
    }

    private void execute(String sql) {
        try {
            Statement st = jdbc.getDataSource().getConnection().createStatement();
            try { st.execute(sql); } finally { st.close(); }
        } catch (Exception e) {
            throw new RuntimeException("建表失败: " + e.getMessage(), e);
        }
    }

    // ==================== 报表 CRUD ====================

    public List<String> listReportNames() {
        return jdbc.queryForList("SELECT name FROM weixuan_report_def ORDER BY update_time DESC", String.class);
    }

    public String loadReport(String name) {
        List<String> list = jdbc.query("SELECT content FROM weixuan_report_def WHERE name = ?",
                new org.springframework.jdbc.core.RowMapper<String>() {
                    public String mapRow(ResultSet rs, int rowNum) throws java.sql.SQLException {
                        return rs.getString(1);
                    }
                }, name);
        return list.isEmpty() ? null : list.get(0);
    }

    public void saveReport(String name, String content) {
        // 未指定类型时保留原类型，避免预置/内置报表被普通保存重置为 custom
        saveReport(name, content, reportType(name));
    }

    public void saveReport(String name, String content, String reportType) {
        String now = now();
        String type = reportType == null || reportType.trim().length() == 0 ? "custom" : reportType.trim();
        String sql;
        Object[] args;
        if ("mysql".equals(dialect)) {
            sql = "INSERT INTO weixuan_report_def(name,content,report_type,update_time) VALUES(?,?,?,?) "
                    + "ON DUPLICATE KEY UPDATE content=?,update_time=?";
            args = new Object[]{ name, content, type, now, content, now };
        } else if ("postgres".equals(dialect) || "highgo".equals(dialect)) {
            sql = "INSERT INTO weixuan_report_def(name,content,report_type,update_time) VALUES(?,?,?,?) "
                    + "ON CONFLICT(name) DO UPDATE SET content=excluded.content, "
                    + "report_type=excluded.report_type, update_time=excluded.update_time";
            args = new Object[]{ name, content, type, now };
        } else if ("h2".equals(dialect)) {
            sql = "MERGE INTO weixuan_report_def(name,content,report_type,update_time) KEY(name) VALUES(?,?,?,?)";
            args = new Object[]{ name, content, type, now };
        } else { // oracle / 达梦 兼容写法
            sql = "MERGE INTO weixuan_report_def t USING (SELECT ? n FROM DUAL) s ON (t.name=s.n) "
                    + "WHEN MATCHED THEN UPDATE SET t.content=?,t.update_time=? "
                    + "WHEN NOT MATCHED THEN INSERT(name,content,report_type,update_time) VALUES(?,?,?,?)";
            args = new Object[]{ name, content, now, name, content, type, now };
        }
        jdbc.update(sql, args);
    }

    /** 报表类型（builtin/preset/custom） */
    public String reportType(String name) {
        List<String> r = jdbc.queryForList("SELECT report_type FROM weixuan_report_def WHERE name=?", String.class, name);
        return r.isEmpty() ? "custom" : r.get(0);
    }

    public void deleteReport(String name) {
        jdbc.update("DELETE FROM weixuan_report_def WHERE name = ?", name);
    }

    // ==================== 元数据 CRUD（config 存整条 JSON）====================

    public List<Map<String, Object>> listMeta(String table) {
        final String t = checkTable(table);
        return jdbc.query("SELECT config FROM " + t + " ORDER BY update_time DESC",
                new org.springframework.jdbc.core.RowMapper<Map<String, Object>>() {
                    @SuppressWarnings("unchecked")
                    public Map<String, Object> mapRow(ResultSet rs, int rowNum) throws java.sql.SQLException {
                        try { return mapper.readValue(rs.getString(1), Map.class); }
                        catch (Exception e) { return null; }
                    }
                });
    }

    public void saveMeta(String table, Map<String, Object> item) {
        final String t = checkTable(table);
        String id = String.valueOf(item.get("id"));
        String name = String.valueOf(item.get("name") == null ? "" : item.get("name"));
        String config;
        try { config = mapper.writeValueAsString(item); }
        catch (Exception e) { throw new RuntimeException("序列化元数据失败", e); }
        String now = now();
        String dsId = "weixuan_report_dataset".equals(t) && item.get("datasourceId") != null
                ? String.valueOf(item.get("datasourceId")) : "";

        boolean isDataset = "weixuan_report_dataset".equals(t);
        // 数据集表带 datasource_id 列，数据源表不带（建表时区分）
        String cols = isDataset ? "(id,name,datasource_id,config,update_time)" : "(id,name,config,update_time)";
        String ph = isDataset ? "(?,?,?,?,?)" : "(?,?,?,?)";
        Object[] insArgs = isDataset
                ? new Object[]{ id, name, dsId, config, now }
                : new Object[]{ id, name, config, now };

        String sql;
        Object[] args;
        if ("mysql".equals(dialect)) {
            sql = "INSERT INTO " + t + cols + " VALUES" + ph
                    + " ON DUPLICATE KEY UPDATE name=?,config=?,update_time=?";
            Object[] tail = new Object[]{ name, config, now };
            args = new Object[insArgs.length + tail.length];
            System.arraycopy(insArgs, 0, args, 0, insArgs.length);
            System.arraycopy(tail, 0, args, insArgs.length, tail.length);
        } else if ("postgres".equals(dialect) || "highgo".equals(dialect)) {
            sql = "INSERT INTO " + t + cols + " VALUES" + ph
                    + " ON CONFLICT(id) DO UPDATE SET name=excluded.name, "
                    + "config=excluded.config, update_time=excluded.update_time";
            args = insArgs;
        } else if ("h2".equals(dialect)) {
            sql = "MERGE INTO " + t + cols + " KEY(id) VALUES" + ph;
            args = insArgs;
        } else {
            jdbc.update("DELETE FROM " + t + " WHERE id = ?", id);
            sql = "INSERT INTO " + t + cols + " VALUES" + ph;
            args = insArgs;
        }
        jdbc.update(sql, args);
    }

    public void deleteMeta(String table, String id) {
        jdbc.update("DELETE FROM " + checkTable(table) + " WHERE id = ?", id);
    }

    public void deleteDatasetsBySource(String datasourceId) {
        jdbc.update("DELETE FROM weixuan_report_dataset WHERE datasource_id = ?", datasourceId);
    }

    private String checkTable(String table) {
        if (!"weixuan_report_datasource".equals(table) && !"weixuan_report_dataset".equals(table)) {
            throw new IllegalArgumentException("未知元数据表: " + table);
        }
        return table;
    }

    private String now() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date());
    }

    // ==================== 首次启动迁移旧文件 ====================

    @SuppressWarnings("unchecked")
    private void migrateFromFiles() {
        try {
            // 报表 XML：仅在表为空时迁移，避免覆盖用户后续在库里的修改
            if (jdbc.queryForObject("SELECT COUNT(*) FROM weixuan_report_def", Integer.class) == 0) {
                File dir = resolveBase("weixuan-files");
                if (dir.isDirectory()) {
                    File[] files = dir.listFiles();
                    if (files != null) {
                        for (File f : files) {
                            if (!f.getName().toLowerCase().endsWith(".weixuan.xml")) continue;
                            try {
                                byte[] bytes = org.apache.commons.io.FileUtils.readFileToByteArray(f);
                                saveReport(f.getName(), new String(bytes, "utf-8"));
                            } catch (Exception e) { /* 跳过单个损坏文件 */ }
                        }
                    }
                }
            }
            // 数据集 / 数据源 JSON
            migrateMetaJson("weixuan_report_datasource", "datasources.json");
            migrateMetaJson("weixuan_report_dataset", "datasets.json");
        } catch (Exception e) {
            // 迁移失败不影响服务启动
        }
    }

    @SuppressWarnings("unchecked")
    private void migrateMetaJson(String table, String fileName) {
        try {
            if (jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class) > 0) return;
            File f = new File(resolveBase("weixuan-meta"), fileName);
            if (!f.exists()) return;
            List<Map<String, Object>> list = mapper.readValue(f, List.class);
            if (list == null) return;
            for (Map<String, Object> item : list) saveMeta(table, item);
        } catch (Exception e) { /* 迁移失败不阻断启动 */ }
    }

    /** 相对路径基于 JVM 工作目录解析为绝对路径 */
    private File resolveBase(String rel) {
        File f = new File(rel);
        if (f.isAbsolute()) return f;
        String userDir = System.getProperty("user.dir");
        return userDir == null ? f : new File(userDir, rel);
    }

    public String getDialect() { return dialect; }
}
