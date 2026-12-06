package com.weixuan.reports.service;

import java.beans.PropertyDescriptor;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import org.apache.commons.beanutils.PropertyUtils;
import org.apache.commons.lang3.StringUtils;
import org.codehaus.jackson.map.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.core.PreparedStatementCreatorFactory;
import org.springframework.jdbc.core.SqlParameter;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterUtils;
import org.springframework.jdbc.core.namedparam.ParsedSql;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.support.JdbcUtils;
import org.springframework.stereotype.Service;

import com.weixuan.report.autoconfigure.HostDefaultDatasource;
import com.weixuan.reports.Utils;
import com.weixuan.reports.service.dto.ConnectionParam;
import com.weixuan.reports.service.dto.DataResult;
import com.weixuan.reports.build.Context;
import com.weixuan.reports.definition.dataset.Field;
import com.weixuan.reports.definition.datasource.BuildinDatasource;
import com.weixuan.reports.definition.datasource.DataType;
import com.weixuan.reports.expression.ExpressionUtils;
import com.weixuan.reports.expression.model.Expression;
import com.weixuan.reports.expression.model.data.ExpressionData;
import com.weixuan.reports.expression.model.data.ObjectExpressionData;
import com.weixuan.reports.utils.ProcedureUtils;

/**
 * 数据源服务
 * 重写自 DatasourceServletAction，用 ConnectionParam DTO 替代 HttpServletRequest。
 *
 * @author weixuan
 */
@Service
public class DatasourceService {
    @Autowired
    private ApplicationContext applicationContext;
    @Autowired
    private DriverService driverService;
    /** 宿主项目主 DataSource（含 dynamic-datasource 的 primary），用于「项目默认数据源」 */
    @Autowired
    private ObjectProvider<DataSource> hostDataSources;

    /** 内置数据源名称列表 */
    public List<String> loadBuildinDatasources() {
        List<String> names = new ArrayList<String>();
        for (BuildinDatasource ds : Utils.getBuildinDatasources()) {
            names.add(ds.name());
        }
        return names;
    }

    /** Spring Bean 中符合 (String,String,Map) 签名的方法名 */
    public List<String> loadMethods(String beanId) {
        Object obj = applicationContext.getBean(beanId);
        Method[] methods = obj.getClass().getMethods();
        List<String> result = new ArrayList<String>();
        for (Method method : methods) {
            Class<?>[] types = method.getParameterTypes();
            if (types.length != 3) continue;
            if (!String.class.isAssignableFrom(types[0])) continue;
            if (!String.class.isAssignableFrom(types[1])) continue;
            if (!Map.class.isAssignableFrom(types[2])) continue;
            result.add(method.getName());
        }
        return result;
    }

    /** Java Bean 属性列表 */
    public List<Field> buildClass(String clazz) {
        List<Field> result = new ArrayList<Field>();
        try {
            Class<?> target = Class.forName(clazz);
            PropertyDescriptor[] descriptors = PropertyUtils.getPropertyDescriptors(target);
            for (PropertyDescriptor pd : descriptors) {
                if ("class".equals(pd.getName())) continue;
                result.add(new Field(pd.getName()));
            }
        } catch (Exception e) {
            throw new RuntimeException("Build class failed: " + e.getMessage(), e);
        }
        return result;
    }

    /** 数据库表列表 */
    public List<Map<String, String>> buildDatabaseTables(ConnectionParam param) {
        Connection conn = null;
        ResultSet rs = null;
        try {
            conn = buildConnection(param);
            DatabaseMetaData metaData = conn.getMetaData();
            String url = metaData.getURL();
            String schema = null;
            if (url != null && url.toLowerCase().contains("oracle")) {
                schema = metaData.getUserName();
            }
            List<Map<String, String>> tables = new ArrayList<Map<String, String>>();
            rs = metaData.getTables(null, schema, "%", new String[] { "TABLE", "VIEW" });
            while (rs.next()) {
                Map<String, String> table = new HashMap<String, String>();
                table.put("name", rs.getString("TABLE_NAME"));
                table.put("type", rs.getString("TABLE_TYPE"));
                tables.add(table);
            }
            return tables;
        } catch (Exception e) {
            throw new RuntimeException("Build tables failed: " + e.getMessage(), e);
        } finally {
            JdbcUtils.closeResultSet(rs);
            JdbcUtils.closeConnection(conn);
        }
    }

    /**
     * 业务表列表。去掉系统库里的表，字典关联时用来选表名。
     */
    public List<Map<String, String>> listUserTables(ConnectionParam param) {
        Connection conn = null;
        ResultSet rs = null;
        try {
            conn = buildConnection(param);
            DatabaseMetaData metaData = conn.getMetaData();
            String url = metaData.getURL();
            String schema = null;
            if (url != null && url.toLowerCase().contains("oracle")) {
                schema = metaData.getUserName();
            }
            List<Map<String, String>> tables = new ArrayList<Map<String, String>>();
            java.util.Set<String> seen = new java.util.LinkedHashSet<String>();
            rs = metaData.getTables(null, schema, "%", new String[] { "TABLE", "VIEW" });
            while (rs.next()) {
                String tableSchema = rs.getString("TABLE_SCHEM");
                if (isSystemSchema(tableSchema)) {
                    continue;
                }
                String name = rs.getString("TABLE_NAME");
                if (name == null || name.trim().length() == 0 || !seen.add(name)) {
                    continue;
                }
                Map<String, String> table = new HashMap<String, String>();
                table.put("name", name);
                table.put("type", rs.getString("TABLE_TYPE"));
                tables.add(table);
            }
            return tables;
        } catch (Exception e) {
            throw new RuntimeException("Build tables failed: " + e.getMessage(), e);
        } finally {
            JdbcUtils.closeResultSet(rs);
            JdbcUtils.closeConnection(conn);
        }
    }

    private static boolean isSystemSchema(String schema) {
        if (schema == null) {
            return false;
        }
        String text = schema.trim().toLowerCase();
        return "pg_catalog".equals(text)
                || "information_schema".equals(text)
                || "sys".equals(text)
                || "mysql".equals(text)
                || "performance_schema".equals(text)
                || "syscat".equals(text)
                || "sysibm".equals(text)
                || text.startsWith("pg_toast");
    }

    /** 根据 SQL 解析字段 */
    public List<Field> buildFields(ConnectionParam param) {
        Connection conn = null;
        final List<Field> fields = new ArrayList<Field>();
        try {
            conn = buildConnection(param);
            Map<String, Object> params = buildParameters(param.getParameters());
            String sql = parseSql(param.getSql(), params);
            if (ProcedureUtils.isProcedure(sql)) {
                fields.addAll(ProcedureUtils.procedureColumnsQuery(sql, params, conn));
            } else {
                DataSource dataSource = new SingleConnectionDataSource(conn, false);
                NamedParameterJdbcTemplate jdbc = new NamedParameterJdbcTemplate(dataSource);
                PreparedStatementCreator creator = getPreparedStatementCreator(sql, new MapSqlParameterSource(params));
                jdbc.getJdbcOperations().execute(creator, new PreparedStatementCallback<Object>() {
                    public Object doInPreparedStatement(PreparedStatement ps) throws SQLException, DataAccessException {
                        ResultSet rs = null;
                        try {
                            rs = ps.executeQuery();
                            ResultSetMetaData metadata = rs.getMetaData();
                            int columnCount = metadata.getColumnCount();
                            for (int i = 0; i < columnCount; i++) {
                                fields.add(new Field(metadata.getColumnLabel(i + 1)));
                            }
                            return null;
                        } finally {
                            JdbcUtils.closeResultSet(rs);
                        }
                    }
                });
            }
            return fields;
        } catch (Exception e) {
            throw new RuntimeException("Build fields failed: " + e.getMessage(), e);
        } finally {
            JdbcUtils.closeConnection(conn);
        }
    }

    /** 按连接参数执行查询，最多返回 limit 行。字典读取用它，避免预览接口截断到 500 行。 */
    public List<Map<String, Object>> queryList(ConnectionParam param, int limit) {
        Connection conn = null;
        try {
            Map<String, Object> params = buildParameters(param.getParameters());
            String sql = parseSql(param.getSql(), params);
            conn = buildConnection(param);
            List<Map<String, Object>> list;
            if (ProcedureUtils.isProcedure(sql)) {
                list = ProcedureUtils.procedureQuery(sql, params, conn);
            } else {
                DataSource dataSource = new SingleConnectionDataSource(conn, false);
                NamedParameterJdbcTemplate jdbc = new NamedParameterJdbcTemplate(dataSource);
                list = jdbc.queryForList(sql, params);
            }
            if (list == null) {
                return new ArrayList<Map<String, Object>>();
            }
            int max = limit <= 0 ? list.size() : Math.min(list.size(), limit);
            if (max == list.size()) {
                return list;
            }
            return new ArrayList<Map<String, Object>>(list.subList(0, max));
        } catch (Exception e) {
            throw new RuntimeException("Query failed: " + e.getMessage(), e);
        } finally {
            if (conn != null) {
                try { conn.close(); } catch (Exception ignore) { }
            }
        }
    }

    /** 预览数据（最多 500 行） */
    public DataResult previewData(ConnectionParam param) {
        Connection conn = null;
        try {
            Map<String, Object> params = buildParameters(param.getParameters());
            String sql = parseSql(param.getSql(), params);
            conn = buildConnection(param);
            List<Map<String, Object>> list;
            if (ProcedureUtils.isProcedure(sql)) {
                list = ProcedureUtils.procedureQuery(sql, params, conn);
            } else {
                DataSource dataSource = new SingleConnectionDataSource(conn, false);
                NamedParameterJdbcTemplate jdbc = new NamedParameterJdbcTemplate(dataSource);
                list = jdbc.queryForList(sql, params);
            }
            int size = list.size();
            int currentTotal = Math.min(size, 500);
            List<Map<String, Object>> sub = new ArrayList<Map<String, Object>>();
            for (int i = 0; i < currentTotal; i++) sub.add(list.get(i));

            DataResult result = new DataResult();
            List<String> fields = new ArrayList<String>();
            if (size > 0) fields.addAll(list.get(0).keySet());
            result.setFields(fields);
            result.setCurrentTotal(currentTotal);
            result.setData(sub);
            result.setTotal(size);
            return result;
        } catch (Exception e) {
            throw new RuntimeException("Preview data failed: " + e.getMessage(), e);
        } finally {
            if (conn != null) {
                try { conn.close(); } catch (Exception ignore) { }
            }
        }
    }

    /** 测试连接（与取数共用同一套连接逻辑） */
    public Map<String, Object> testConnection(ConnectionParam param) {
        Connection conn = null;
        Map<String, Object> result = new HashMap<String, Object>();
        try {
            conn = buildConnection(param);
            result.put("result", true);
        } catch (Exception e) {
            result.put("error", e.getMessage() == null ? e.toString() : e.getMessage());
            result.put("result", false);
        } finally {
            if (conn != null) {
                try { conn.close(); } catch (Exception ignore) { }
            }
        }
        return result;
    }

    /**
     * 宿主项目默认数据源信息（不含密码），供前端展示与「项目默认数据源」选项使用。
     * 报表作为依赖被引用时，宿主必然已配置主数据源，页面据此不再提示放驱动 jar。
     */
    public Map<String, Object> defaultDatasourceInfo() {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("name", HostDefaultDatasource.NAME);
        DataSource ds = null;
        try {
            ds = hostDataSources == null ? null : hostDataSources.getIfAvailable();
        } catch (Exception ignore) { }
        m.put("available", ds != null);
        if (ds == null) return m;
        Connection conn = null;
        try {
            conn = ds.getConnection();
            DatabaseMetaData md = conn.getMetaData();
            m.put("url", md.getURL());
            m.put("username", md.getUserName());
            m.put("product", md.getDatabaseProductName());
            m.put("driverName", md.getDriverName());
        } catch (Exception e) {
            m.put("error", e.getMessage() == null ? e.toString() : e.getMessage());
        } finally {
            if (conn != null) { try { conn.close(); } catch (Exception ignore) { } }
        }
        return m;
    }

    // ==================== 私有方法 ====================

    private Connection buildConnection(ConnectionParam param) throws Exception {
        if ("jdbc".equals(param.getType())) {
            // 项目默认数据源：不带 URL 与驱动类，直接复用宿主主 DataSource
            if (param.isUseDefault()
                    || (StringUtils.isBlank(param.getUrl()) && StringUtils.isBlank(param.getDriver()))) {
                return hostConnection();
            }
            // 驱动优先取 classpath（项目自带），缺失时才回退 drivers 目录
            return driverService.getConnection(param.getDriver(), param.getUrl(),
                    param.getUsername(), param.getPassword());
        }
        Connection conn = Utils.getBuildinConnection(param.getName());
        // Utils 收集 BuildinDatasource 的时机可能早于自动配置，这里补一次兜底
        if (conn == null && HostDefaultDatasource.NAME.equals(param.getName())) {
            conn = hostConnection();
        }
        if (conn == null) {
            throw new IllegalStateException("Buildin datasource [" + param.getName() + "] not exist.");
        }
        return conn;
    }

    /** 取宿主项目主 DataSource 的连接 */
    private Connection hostConnection() throws Exception {
        DataSource ds = hostDataSources == null ? null : hostDataSources.getIfAvailable();
        if (ds == null) {
            throw new IllegalStateException(
                    "未找到宿主项目主 DataSource，请配置 spring.datasource.*，或改用 JDBC 数据源手动填写连接信息");
        }
        return ds.getConnection();
    }

    private PreparedStatementCreator getPreparedStatementCreator(String sql, SqlParameterSource source) {
        ParsedSql parsed = NamedParameterUtils.parseSqlStatement(sql);
        String sqlToUse = NamedParameterUtils.substituteNamedParameters(parsed, source);
        Object[] params = NamedParameterUtils.buildValueArray(parsed, source, null);
        List<SqlParameter> declared = NamedParameterUtils.buildSqlParameterList(parsed, source);
        PreparedStatementCreatorFactory factory = new PreparedStatementCreatorFactory(sqlToUse, declared);
        return factory.newPreparedStatementCreator(params);
    }

    private String parseSql(String sql, Map<String, Object> parameters) {
        if (sql == null) return null;
        sql = sql.trim();
        Context context = new Context(applicationContext, parameters);
        if (sql.startsWith(ExpressionUtils.EXPR_PREFIX) && sql.endsWith(ExpressionUtils.EXPR_SUFFIX)) {
            sql = sql.substring(2, sql.length() - 1);
            return executeSqlExpr(ExpressionUtils.parseExpression(sql), context);
        }
        String result = sql;
        Pattern pattern = Pattern.compile("\\$\\{.*?\\}");
        Matcher matcher = pattern.matcher(result);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String expr = matcher.group().substring(2, matcher.group().length() - 1);
            String value = executeSqlExpr(ExpressionUtils.parseExpression(expr), context);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(value == null ? "" : value));
        }
        matcher.appendTail(sb);
        Utils.logToConsole("DESIGN SQL:" + sb.toString());
        return sb.toString();
    }

    private String executeSqlExpr(Expression expr, Context context) {
        ExpressionData<?> data = expr.execute(null, null, context);
        if (data instanceof ObjectExpressionData) {
            Object obj = ((ObjectExpressionData) data).getData();
            if (obj != null) return obj.toString().replaceAll("\\\\", "");
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> buildParameters(String parameters) throws Exception {
        Map<String, Object> map = new HashMap<String, Object>();
        if (StringUtils.isBlank(parameters)) return map;
        ObjectMapper mapper = new ObjectMapper();
        List<Map<String, Object>> list = mapper.readValue(parameters, ArrayList.class);
        for (Map<String, Object> param : list) {
            String name = param.get("name").toString();
            DataType type = DataType.valueOf(param.get("type").toString());
            String defaultValue = (String) param.get("defaultValue");
            if (defaultValue == null || defaultValue.equals("")) {
                switch (type) {
                    case Boolean: map.put(name, false); break;
                    case Date: map.put(name, new Date()); break;
                    case Float: map.put(name, new Float(0)); break;
                    case Integer: map.put(name, 0); break;
                    case String: map.put(name, defaultValue == null ? "null" : ""); break;
                    case List: map.put(name, new ArrayList<Object>()); break;
                }
            } else {
                map.put(name, type.parse(defaultValue));
            }
        }
        return map;
    }
}
