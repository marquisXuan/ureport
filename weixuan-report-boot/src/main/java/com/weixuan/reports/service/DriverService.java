package com.weixuan.reports.service;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLClassLoader;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * JDBC 驱动服务。
 *
 * <p>两种驱动来源，按优先级自动选择，用户不需要关心：</p>
 * <ol>
 *   <li><b>项目 classpath</b>：宿主工程（或独立运行工程）依赖里已自带的驱动，
 *       绝大多数场景走这里，<b>不需要往 drivers 目录放 jar</b>；</li>
 *   <li><b>drivers 目录</b>：连接项目以外的数据库、且驱动确实不在 classpath 时，
 *       把 jar 放到该目录，用自定义 ClassLoader 加载。</li>
 * </ol>
 *
 * <p>同时向下提供「数据库类型」元数据（驱动类 / 默认端口 / URL 模板 / 是否就绪），
 * 供前端按 IP、端口、库名快捷生成 JDBC URL。</p>
 *
 * @author weixuan
 */
@Service
public class DriverService {
    @Value("${weixuan.driverDir:./drivers}")
    private String driverDir;

    /** 一种数据库类型的连接模板信息 */
    public static final class DbType {
        public final String key;
        public final String label;
        public final String driver;
        public final int port;          // 0 表示该类型不使用端口
        public final String urlTemplate;
        public final String[] aliases;  // 可替代的驱动类

        DbType(String key, String label, String driver, int port, String urlTemplate, String... aliases) {
            this.key = key;
            this.label = label;
            this.driver = driver;
            this.port = port;
            this.urlTemplate = urlTemplate;
            this.aliases = aliases == null ? new String[0] : aliases;
        }
    }

    /**
     * 内置数据库类型。{host} / {port} / {db} 由前端替换后即为完整 JDBC URL。
     * 瀚高同时列出「PostgreSQL 兼容驱动」与「原厂驱动」：档案项目用的是前者
     * （org.postgresql.Driver + jdbc:postgresql://），选它才不会提示缺驱动。
     */
    private static final List<DbType> DB_TYPES = Arrays.asList(
            new DbType("mysql", "MySQL", "com.mysql.cj.jdbc.Driver", 3306,
                    "jdbc:mysql://{host}:{port}/{db}?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai",
                    "com.mysql.jdbc.Driver"),
            new DbType("postgresql", "PostgreSQL", "org.postgresql.Driver", 5432,
                    "jdbc:postgresql://{host}:{port}/{db}"),
            new DbType("highgo-pg", "瀚高 HighGo（PostgreSQL 兼容驱动，推荐）", "org.postgresql.Driver", 5866,
                    "jdbc:postgresql://{host}:{port}/{db}", "com.highgo.jdbc.Driver"),
            new DbType("highgo", "瀚高 HighGo（原厂驱动）", "com.highgo.jdbc.Driver", 5866,
                    "jdbc:highgo://{host}:{port}/{db}", "org.postgresql.Driver"),
            new DbType("dm", "达梦 DM", "dm.jdbc.driver.DmDriver", 5236,
                    "jdbc:dm://{host}:{port}/{db}"),
            new DbType("kingbase", "人大金仓 Kingbase", "com.kingbase8.Driver", 54321,
                    "jdbc:kingbase8://{host}:{port}/{db}"),
            new DbType("oracle", "Oracle（SID）", "oracle.jdbc.OracleDriver", 1521,
                    "jdbc:oracle:thin:@{host}:{port}:{db}", "oracle.jdbc.driver.OracleDriver"),
            new DbType("oracle-service", "Oracle（服务名）", "oracle.jdbc.OracleDriver", 1521,
                    "jdbc:oracle:thin:@//{host}:{port}/{db}", "oracle.jdbc.driver.OracleDriver"),
            new DbType("sqlserver", "SQL Server", "com.microsoft.sqlserver.jdbc.SQLServerDriver", 1433,
                    "jdbc:sqlserver://{host}:{port};DatabaseName={db}"),
            new DbType("h2", "H2（TCP）", "org.h2.Driver", 9092,
                    "jdbc:h2:tcp://{host}:{port}/~/{db}"),
            new DbType("sqlite", "SQLite", "org.sqlite.JDBC", 0,
                    "jdbc:sqlite:{db}"),
            new DbType("custom", "自定义（手动填写驱动与 URL）", "", 0, "")
    );

    /** 旧接口 /meta/drivers 使用的扁平驱动列表（保持兼容） */
    private static final Map<String, String> KNOWN_DRIVERS = new LinkedHashMap<String, String>();
    static {
        for (DbType t : DB_TYPES) {
            if (t.driver.length() == 0) continue;
            KNOWN_DRIVERS.put(t.label, t.driver);
        }
        KNOWN_DRIVERS.put("MySQL 5.x", "com.mysql.jdbc.Driver");
        KNOWN_DRIVERS.put("SQLite", "org.sqlite.JDBC");
    }

    /** 驱动目录路径（绝对路径） */
    public String driverDir() {
        return new File(driverDir).getAbsolutePath();
    }

    /**
     * 列出数据库类型及其驱动就绪状态，供前端快捷生成 JDBC URL。
     * available：主驱动或任一备用驱动在 classpath / drivers 目录中可用。
     * builtIn  ：推荐驱动在项目 classpath 中（无需放 jar）。
     */
    public List<Map<String, Object>> listDbTypes() {
        Set<String> scanned = scanDriverDir();
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        for (DbType t : DB_TYPES) {
            // 驱动类与 URL 模板严格配套：不做跨协议替换，避免出现
            // 「推荐 org.postgresql.Driver 却拼出 jdbc:highgo://」这种连不上的组合
            String driver = t.driver;
            boolean available = "custom".equals(t.key) || isDriverAvailable(driver, scanned);
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("key", t.key);
            m.put("label", t.label);
            m.put("driver", driver);
            m.put("port", t.port);
            m.put("urlTemplate", t.urlTemplate);
            m.put("available", available);
            m.put("builtIn", isClassAvailable(driver));
            m.put("aliases", Arrays.asList(t.aliases));
            list.add(m);
        }
        return list;
    }

    /** 旧接口：列出已知驱动 + 从驱动目录 jar 中扫描到的驱动 */
    public List<Map<String, String>> listDrivers() {
        Set<String> scanned = scanDriverDir();
        List<Map<String, String>> list = new ArrayList<Map<String, String>>();
        for (Map.Entry<String, String> e : KNOWN_DRIVERS.entrySet()) {
            Map<String, String> m = new HashMap<String, String>();
            m.put("label", e.getKey());
            m.put("clazz", e.getValue());
            m.put("available", String.valueOf(isDriverAvailable(e.getValue(), scanned)));
            m.put("builtIn", String.valueOf(isClassAvailable(e.getValue())));
            list.add(m);
        }
        for (String cls : scanned) {
            if (KNOWN_DRIVERS.containsValue(cls)) continue;
            Map<String, String> m = new HashMap<String, String>();
            m.put("label", cls.substring(cls.lastIndexOf('.') + 1));
            m.put("clazz", cls);
            m.put("available", "true");
            m.put("builtIn", "false");
            list.add(m);
        }
        return list;
    }

    /**
     * 建立连接：优先用 classpath 里已有的驱动（宿主项目自带的驱动走这里），
     * 只有驱动类确实不在 classpath 时才从 drivers 目录加载 jar。
     * 因此 customDriver 开关不再是必填项，旧的 customDriver=true 配置依然可用。
     */
    public Connection getConnection(String driverClass, String url, String username, String password) throws Exception {
        if (driverClass == null || driverClass.trim().length() == 0) {
            throw new IllegalArgumentException("请填写 JDBC 驱动类名");
        }
        final String dc = driverClass.trim();
        Properties props = new Properties();
        if (username != null) props.put("user", username);
        if (password != null) props.put("password", password);

        try {
            Class.forName(dc, true, Thread.currentThread().getContextClassLoader());
            return DriverManager.getConnection(url, props);
        } catch (ClassNotFoundException notInClasspath) {
            ClassLoader old = Thread.currentThread().getContextClassLoader();
            try {
                ClassLoader cl = buildClassLoader();
                Thread.currentThread().setContextClassLoader(cl);
                Class<?> clazz = Class.forName(dc, true, cl);
                Driver driver = (Driver) clazz.newInstance();
                Connection conn = driver.connect(url, props);
                if (conn == null) {
                    throw new SQLException("驱动 " + dc + " 不接受该 JDBC URL：" + url);
                }
                return conn;
            } finally {
                Thread.currentThread().setContextClassLoader(old);
            }
        }
    }

    /** 用驱动目录的 jar + classpath 建立 ClassLoader */
    public ClassLoader buildClassLoader() {
        File dir = new File(driverDir);
        List<URL> urls = new ArrayList<URL>();
        if (dir.exists() && dir.isDirectory()) {
            File[] jars = dir.listFiles();
            if (jars != null) {
                for (File jar : jars) {
                    if (jar.getName().toLowerCase().endsWith(".jar")) {
                        try { urls.add(jar.toURI().toURL()); } catch (Exception ignore) { }
                    }
                }
            }
        }
        return new URLClassLoader(urls.toArray(new URL[urls.size()]),
                Thread.currentThread().getContextClassLoader());
    }

    // ==================== 私有 ====================

    private boolean isDriverAvailable(String clazz, Set<String> scanned) {
        return clazz != null && clazz.length() > 0
                && (isClassAvailable(clazz) || scanned.contains(clazz));
    }

    private boolean isClassAvailable(String clazz) {
        if (clazz == null || clazz.length() == 0) return false;
        try {
            Class.forName(clazz, false, Thread.currentThread().getContextClassLoader());
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 扫描 drivers 目录下所有 jar 的 META-INF/services/java.sql.Driver */
    private Set<String> scanDriverDir() {
        Set<String> found = new LinkedHashSet<String>();
        File dir = new File(driverDir);
        if (!dir.exists() || !dir.isDirectory()) return found;
        File[] jars = dir.listFiles();
        if (jars == null) return found;
        for (File jar : jars) {
            if (!jar.getName().toLowerCase().endsWith(".jar")) continue;
            found.addAll(scanJar(jar));
        }
        return found;
    }

    /** 从 jar 的 SPI 文件读取驱动类名；无则跳过 */
    private List<String> scanJar(File jar) {
        List<String> result = new ArrayList<String>();
        JarFile jf = null;
        try {
            jf = new JarFile(jar);
            JarEntry entry = jf.getJarEntry("META-INF/services/java.sql.Driver");
            if (entry == null) return result;
            InputStream in = jf.getInputStream(entry);
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.length() == 0 || line.startsWith("#")) continue;
                result.add(line);
            }
            reader.close();
        } catch (Exception e) { /* 忽略单个 jar */ }
        finally {
            if (jf != null) { try { jf.close(); } catch (Exception ignore) { } }
        }
        return result;
    }
}
