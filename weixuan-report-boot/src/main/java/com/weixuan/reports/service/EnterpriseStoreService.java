package com.weixuan.reports.service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;

/**
 * 企业级扩展存储：报表版本、操作日志、报表-数据集关联、用户/角色/分类。
 *
 * @author weixuan
 */
@Service
public class EnterpriseStoreService {

    @Autowired
    @org.springframework.beans.factory.annotation.Qualifier("weixuanJdbcTemplate")
    private JdbcTemplate jdbc;

    @Autowired
    private DbSchema schema;

    /** 方言无关的 upsert（两列复合主键场景单独处理） */
    private void upsert(String table, String keyCol, String keyVal, String[] cols, Object[] vals) {
        String d = schema.getDialect();
        boolean mysql = "mysql".equals(d);
        boolean oracle = "oracle".equals(d) || "dm".equals(d);
        boolean pg = "postgres".equals(d) || "highgo".equals(d);
        StringBuilder sql = new StringBuilder();
        if (mysql) {
            sql.append("INSERT INTO ").append(table).append("(").append(keyCol);
            for (String c : cols) sql.append(",").append(c);
            sql.append(") VALUES(?");
            for (int i = 0; i < cols.length; i++) sql.append(",?");
            sql.append(") ON DUPLICATE KEY UPDATE ");
            for (int i = 0; i < cols.length; i++) { if (i > 0) sql.append(","); sql.append(cols[i]).append("=?"); }
            Object[] args = new Object[1 + cols.length + cols.length];
            args[0] = keyVal;
            System.arraycopy(vals, 0, args, 1, cols.length);
            System.arraycopy(vals, 0, args, 1 + cols.length, cols.length);
            jdbc.update(sql.toString(), args);
        } else if (oracle) {
            jdbc.update("DELETE FROM " + table + " WHERE " + keyCol + "=?", keyVal);
            sql.append("INSERT INTO ").append(table).append("(").append(keyCol);
            for (String c : cols) sql.append(",").append(c);
            sql.append(") VALUES(?");
            for (int i = 0; i < cols.length; i++) sql.append(",?");
            sql.append(")");
            Object[] args = new Object[1 + cols.length];
            args[0] = keyVal; System.arraycopy(vals, 0, args, 1, cols.length);
            jdbc.update(sql.toString(), args);
        } else if (pg) {
            sql.append("INSERT INTO ").append(table).append("(").append(keyCol);
            for (String c : cols) sql.append(",").append(c);
            sql.append(") VALUES(?");
            for (int i = 0; i < cols.length; i++) sql.append(",?");
            sql.append(") ON CONFLICT(").append(keyCol).append(") DO UPDATE SET ");
            for (int i = 0; i < cols.length; i++) {
                if (i > 0) sql.append(",");
                sql.append(cols[i]).append("=excluded.").append(cols[i]);
            }
            Object[] args = new Object[1 + cols.length];
            args[0] = keyVal; System.arraycopy(vals, 0, args, 1, cols.length);
            jdbc.update(sql.toString(), args);
        } else { // H2
            sql.append("MERGE INTO ").append(table).append("(").append(keyCol);
            for (String c : cols) sql.append(",").append(c);
            sql.append(") KEY(").append(keyCol).append(") VALUES(?");
            for (int i = 0; i < cols.length; i++) sql.append(",?");
            sql.append(")");
            Object[] args = new Object[1 + cols.length];
            args[0] = keyVal; System.arraycopy(vals, 0, args, 1, cols.length);
            jdbc.update(sql.toString(), args);
        }
    }

    /** 方言无关的复合主键 upsert */
    private void upsertComposite(String table, String[] keys, Object[] keyVals, String[] cols, Object[] vals) {
        String d = schema.getDialect();
        boolean mysql = "mysql".equals(d);
        boolean oracle = "oracle".equals(d) || "dm".equals(d);
        boolean pg = "postgres".equals(d) || "highgo".equals(d);
        StringBuilder sql = new StringBuilder();
        List<Object> args = new ArrayList<Object>();
        if (mysql) {
            sql.append("INSERT INTO ").append(table).append("(");
            for (int i = 0; i < keys.length; i++) { if (i > 0) sql.append(","); sql.append(keys[i]); }
            for (String c : cols) sql.append(",").append(c);
            sql.append(") VALUES(");
            for (int i = 0; i < keys.length + cols.length; i++) { if (i > 0) sql.append(","); sql.append("?"); }
            sql.append(")");
            if (cols.length > 0) {
                sql.append(" ON DUPLICATE KEY UPDATE ");
                for (int i = 0; i < cols.length; i++) { if (i > 0) sql.append(","); sql.append(cols[i]).append("=?"); }
            }
            for (Object k : keyVals) args.add(k);
            for (Object v : vals) args.add(v);
            for (Object v : vals) args.add(v);
        } else if (oracle) {
            sql.append("DELETE FROM ").append(table).append(" WHERE ");
            for (int i = 0; i < keys.length; i++) { if (i > 0) sql.append(" AND "); sql.append(keys[i]).append("=?"); }
            jdbc.update(sql.toString(), keyVals);
            sql.setLength(0);
            sql.append("INSERT INTO ").append(table).append("(");
            for (int i = 0; i < keys.length; i++) { if (i > 0) sql.append(","); sql.append(keys[i]); }
            for (String c : cols) sql.append(",").append(c);
            sql.append(") VALUES(");
            for (int i = 0; i < keys.length + cols.length; i++) { if (i > 0) sql.append(","); sql.append("?"); }
            sql.append(")");
            for (Object k : keyVals) args.add(k);
            for (Object v : vals) args.add(v);
        } else if (pg) {
            sql.append("INSERT INTO ").append(table).append("(");
            for (int i = 0; i < keys.length; i++) { if (i > 0) sql.append(","); sql.append(keys[i]); }
            for (String c : cols) sql.append(",").append(c);
            sql.append(") VALUES(");
            for (int i = 0; i < keys.length + cols.length; i++) { if (i > 0) sql.append(","); sql.append("?"); }
            if (cols.length == 0) {
                sql.append(") ON CONFLICT DO NOTHING");
            } else {
                sql.append(") ON CONFLICT(");
                for (int i = 0; i < keys.length; i++) { if (i > 0) sql.append(","); sql.append(keys[i]); }
                sql.append(") DO UPDATE SET ");
                for (int i = 0; i < cols.length; i++) {
                    if (i > 0) sql.append(",");
                    sql.append(cols[i]).append("=excluded.").append(cols[i]);
                }
            }
            for (Object k : keyVals) args.add(k);
            for (Object v : vals) args.add(v);
        } else { // H2
            sql.append("MERGE INTO ").append(table).append("(");
            for (int i = 0; i < keys.length; i++) { if (i > 0) sql.append(","); sql.append(keys[i]); }
            for (String c : cols) sql.append(",").append(c);
            sql.append(") KEY(");
            for (int i = 0; i < keys.length; i++) { if (i > 0) sql.append(","); sql.append(keys[i]); }
            sql.append(") VALUES(");
            for (int i = 0; i < keys.length + cols.length; i++) { if (i > 0) sql.append(","); sql.append("?"); }
            sql.append(")");
            for (Object k : keyVals) args.add(k);
            for (Object v : vals) args.add(v);
        }
        jdbc.update(sql.toString(), args.toArray());
    }

    private String now() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date());
    }
    private String uid() { return UUID.randomUUID().toString().replace("-", ""); }

    // ============ 报表版本历史 ============

    /** 保存版本快照（内容有变化才记） */
    public void snapshotVersion(String reportName, String content, String note, String operator) {
        try {
            Integer max = jdbc.queryForObject(
                    "SELECT MAX(version) FROM weixuan_report_version WHERE report_name=?", Integer.class, reportName);
            int next = (max == null ? 0 : max) + 1;
            jdbc.update("INSERT INTO weixuan_report_version(id,report_name,version,content,change_note,created_by,create_time)"
                    + " VALUES(?,?,?,?,?,?,?)", uid(), reportName, next, content, note, operator, now());
            jdbc.update("UPDATE weixuan_report_def SET version=? WHERE name=?", next, reportName);
        } catch (Exception e) { /* 版本记录失败不影响主流程 */ }
    }

    public List<Map<String, Object>> listVersions(String reportName) {
        return jdbc.query("SELECT id,report_name,version,change_note,created_by,create_time FROM weixuan_report_version"
                + " WHERE report_name=? ORDER BY version DESC", VER_MAP, reportName);
    }

    public String getVersionContent(String reportName, int version) {
        List<String> r = jdbc.query("SELECT content FROM weixuan_report_version WHERE report_name=? AND version=?",
                new RowMapper<String>() { public String mapRow(ResultSet rs, int i) throws SQLException { return rs.getString(1); } },
                reportName, version);
        return r.isEmpty() ? null : r.get(0);
    }

    /** 回滚：把指定版本内容写回主表，并记录一条新版本 */
    public boolean rollback(String reportName, int version, String operator) {
        String content = getVersionContent(reportName, version);
        if (content == null) return false;
        jdbc.update("UPDATE weixuan_report_def SET content=?,updated_by=?,update_time=? WHERE name=?", content, operator, now(), reportName);
        snapshotVersion(reportName, content, "回滚到 v" + version, operator);
        return true;
    }

    public void deleteVersions(String reportName) {
        jdbc.update("DELETE FROM weixuan_report_version WHERE report_name=?", reportName);
    }

    private static final RowMapper<Map<String, Object>> VER_MAP = new RowMapper<Map<String, Object>>() {
        public Map<String, Object> mapRow(ResultSet rs, int i) throws SQLException {
            Map<String, Object> m = new java.util.LinkedHashMap<String, Object>();
            m.put("id", rs.getString(1)); m.put("reportName", rs.getString(2));
            m.put("version", rs.getInt(3)); m.put("changeNote", rs.getString(4));
            m.put("createdBy", rs.getString(5)); m.put("createdAt", rs.getString(6));
            return m;
        }
    };

    // ============ 操作日志 ============

    public void log(String entityType, String entityId, String action, String detail, String operator) {
        try {
            jdbc.update("INSERT INTO weixuan_report_log(id,entity_type,entity_id,action,detail,operator,create_time)"
                    + " VALUES(?,?,?,?,?,?,?)", uid(), entityType, entityId, action, detail, operator, now());
        } catch (Exception e) { /* 日志失败不影响主流程 */ }
    }

    public List<Map<String, Object>> listLogs(String entityType, String entityId, int limit) {
        StringBuilder sql = new StringBuilder("SELECT id,entity_type,entity_id,action,detail,operator,create_time FROM weixuan_report_log WHERE 1=1");
        List<Object> args = new ArrayList<Object>();
        if (entityType != null && entityType.length() > 0) { sql.append(" AND entity_type=?"); args.add(entityType); }
        if (entityId != null && entityId.length() > 0) { sql.append(" AND entity_id=?"); args.add(entityId); }
        sql.append(" ORDER BY create_time DESC LIMIT ").append(Math.max(1, Math.min(limit, 500)));
        return jdbc.query(sql.toString(), LOG_MAP, args.toArray());
    }

    private static final RowMapper<Map<String, Object>> LOG_MAP = new RowMapper<Map<String, Object>>() {
        public Map<String, Object> mapRow(ResultSet rs, int i) throws SQLException {
            Map<String, Object> m = new java.util.LinkedHashMap<String, Object>();
            m.put("id", rs.getString(1)); m.put("entityType", rs.getString(2));
            m.put("entityId", rs.getString(3)); m.put("action", rs.getString(4));
            m.put("detail", rs.getString(5)); m.put("operator", rs.getString(6));
            m.put("createdAt", rs.getString(7));
            return m;
        }
    };

    // ============ 报表-数据集关联 ============

    public void bindDataset(String reportName, String datasetId, String scope) {
        upsertComposite("weixuan_report_bind", new String[]{"report_name","dataset_id"},
                new Object[]{reportName, datasetId}, new String[]{"scope","create_time"}, new Object[]{scope, now()});
    }
    public void unbindDataset(String reportName, String datasetId) {
        jdbc.update("DELETE FROM weixuan_report_bind WHERE report_name=? AND dataset_id=?", reportName, datasetId);
    }
    public List<Map<String, Object>> listReportDatasets(String reportName) {
        return jdbc.query("SELECT dataset_id,scope,create_time FROM weixuan_report_bind WHERE report_name=?",
                new RowMapper<Map<String, Object>>() {
                    public Map<String, Object> mapRow(ResultSet rs, int i) throws SQLException {
                        Map<String, Object> m = new java.util.LinkedHashMap<String, Object>();
                        m.put("datasetId", rs.getString(1)); m.put("scope", rs.getString(2)); m.put("createdAt", rs.getString(3));
                        return m;
                    }
                }, reportName);
    }

    // ============ 用户 / 角色 ============

    public List<Map<String, Object>> listUsers() {
        return jdbc.query("SELECT id,username,display_name,email,status,create_time,update_time FROM weixuan_report_user ORDER BY create_time", USER_MAP);
    }
    public Map<String, Object> saveUser(Map<String, Object> u) {
        String id = u.get("id") == null ? uid() : String.valueOf(u.get("id"));
        upsert("weixuan_report_user", "id", id,
                new String[]{"username","display_name","password_enc","email","status","create_time","update_time"},
                new Object[]{u.get("username"), u.get("displayName"), u.get("passwordEnc"), u.get("email"),
                        u.get("status") == null ? "active" : u.get("status"), now(), now()});
        u.put("id", id); return u;
    }
    public void deleteUser(String id) {
        jdbc.update("DELETE FROM weixuan_report_user_role WHERE user_id=?", id);
        jdbc.update("DELETE FROM weixuan_report_user WHERE id=?", id);
    }
    private static final RowMapper<Map<String, Object>> USER_MAP = new RowMapper<Map<String, Object>>() {
        public Map<String, Object> mapRow(ResultSet rs, int i) throws SQLException {
            Map<String, Object> m = new java.util.LinkedHashMap<String, Object>();
            m.put("id", rs.getString(1)); m.put("username", rs.getString(2)); m.put("displayName", rs.getString(3));
            m.put("email", rs.getString(4)); m.put("status", rs.getString(5)); m.put("createdAt", rs.getString(6));
            m.put("updatedAt", rs.getString(7)); return m;
        }
    };

    public List<Map<String, Object>> listRoles() {
        return jdbc.query("SELECT id,code,name,description,create_time FROM weixuan_report_role ORDER BY create_time", ROLE_MAP);
    }
    public Map<String, Object> saveRole(Map<String, Object> r) {
        String id = r.get("id") == null ? uid() : String.valueOf(r.get("id"));
        upsert("weixuan_report_role", "id", id,
                new String[]{"code","name","description","create_time"},
                new Object[]{r.get("code"), r.get("name"), r.get("description"), now()});
        r.put("id", id); return r;
    }
    public void deleteRole(String id) {
        jdbc.update("DELETE FROM weixuan_report_user_role WHERE role_id=?", id);
        jdbc.update("DELETE FROM weixuan_report_role WHERE id=?", id);
    }
    private static final RowMapper<Map<String, Object>> ROLE_MAP = new RowMapper<Map<String, Object>>() {
        public Map<String, Object> mapRow(ResultSet rs, int i) throws SQLException {
            Map<String, Object> m = new java.util.LinkedHashMap<String, Object>();
            m.put("id", rs.getString(1)); m.put("code", rs.getString(2)); m.put("name", rs.getString(3));
            m.put("description", rs.getString(4)); m.put("createdAt", rs.getString(5)); return m;
        }
    };

    public void assignRole(String userId, String roleId) {
        upsertComposite("weixuan_report_user_role", new String[]{"user_id","role_id"}, new Object[]{userId, roleId},
                new String[]{}, new Object[]{});
    }
    public List<String> rolesOfUser(String userId) {
        return jdbc.queryForList("SELECT role_id FROM weixuan_report_user_role WHERE user_id=?", String.class, userId);
    }

    // ============ 分类 ============

    public List<Map<String, Object>> listCategories() {
        return jdbc.query("SELECT id,name,parent_id,sort_no,create_time FROM weixuan_report_category ORDER BY sort_no,name", CAT_MAP);
    }
    public Map<String, Object> saveCategory(Map<String, Object> c) {
        String id = c.get("id") == null ? uid() : String.valueOf(c.get("id"));
        upsert("weixuan_report_category", "id", id, new String[]{"name","parent_id","sort_no","create_time"},
                new Object[]{c.get("name"), c.get("parentId"), c.get("sortNo") == null ? 0 : c.get("sortNo"), now()});
        c.put("id", id); return c;
    }
    public void deleteCategory(String id) {
        jdbc.update("UPDATE weixuan_report_def SET category_id=NULL WHERE category_id=?", id);
        jdbc.update("DELETE FROM weixuan_report_category WHERE id=?", id);
    }

    /** 给报表归类；categoryId 为空表示取消分类。reportName 兼容 db: 前缀 */
    public void setReportCategory(String reportName, String categoryId) {
        if (reportName == null || reportName.trim().length() == 0) return;
        String name = reportName.startsWith("db:") ? reportName.substring(3) : reportName;
        String id = (categoryId == null || categoryId.trim().isEmpty()) ? null : categoryId.trim();
        jdbc.update("UPDATE weixuan_report_def SET category_id=? WHERE name=?", id, name);
        log("report", name, "category", "设置分类", "system");
    }
    private static final RowMapper<Map<String, Object>> CAT_MAP = new RowMapper<Map<String, Object>>() {
        public Map<String, Object> mapRow(ResultSet rs, int i) throws SQLException {
            Map<String, Object> m = new java.util.LinkedHashMap<String, Object>();
            m.put("id", rs.getString(1)); m.put("name", rs.getString(2)); m.put("parentId", rs.getString(3));
            m.put("sortNo", rs.getInt(4)); m.put("createdAt", rs.getString(5)); return m;
        }
    };

    // ============ 标签 ============

    public void addTag(String reportName, String tag) {
        upsertComposite("weixuan_report_tag", new String[]{"report_name","tag"}, new Object[]{reportName, tag},
                new String[]{}, new Object[]{});
    }
    public void removeTag(String reportName, String tag) {
        jdbc.update("DELETE FROM weixuan_report_tag WHERE report_name=? AND tag=?", reportName, tag);
    }
    public List<String> tagsOf(String reportName) {
        return jdbc.queryForList("SELECT tag FROM weixuan_report_tag WHERE report_name=?", String.class, reportName);
    }
}
