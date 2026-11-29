package com.weixuan.reports.service;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLClassLoader;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * JDBC 驱动目录服务：扫描指定目录下的 jar，列出可用驱动类，
 * 并用自定义 ClassLoader 加载驱动建立连接（无需把 jar 放进 classpath）。
 *
 * @author weixuan
 */
@Service
public class DriverService {
    @Value("${weixuan.driverDir:./drivers}")
    private String driverDir;

    /** 内置常见驱动（classpath 已有或提示用户放置 jar） */
    private static final Map<String, String> KNOWN_DRIVERS = new HashMap<String, String>();
    static {
        KNOWN_DRIVERS.put("MySQL", "com.mysql.cj.jdbc.Driver");
        KNOWN_DRIVERS.put("MySQL 5.x", "com.mysql.jdbc.Driver");
        KNOWN_DRIVERS.put("PostgreSQL", "org.postgresql.Driver");
        KNOWN_DRIVERS.put("Oracle", "oracle.jdbc.OracleDriver");
        KNOWN_DRIVERS.put("SQL Server", "com.microsoft.sqlserver.jdbc.SQLServerDriver");
        KNOWN_DRIVERS.put("H2", "org.h2.Driver");
        KNOWN_DRIVERS.put("达梦 DM", "dm.jdbc.driver.DmDriver");
        KNOWN_DRIVERS.put("瀚高 HighGo", "com.highgo.jdbc.Driver");
        KNOWN_DRIVERS.put("人大金仓 Kingbase", "com.kingbase8.Driver");
        KNOWN_DRIVERS.put("SQLite", "org.sqlite.JDBC");
    }

    /** 驱动目录路径（绝对路径） */
    public String driverDir() {
        return new File(driverDir).getAbsolutePath();
    }

    /** 列出已知驱动 + 从驱动目录 jar 中扫描到的驱动 */
    public List<Map<String, String>> listDrivers() {
        Set<String> found = new LinkedHashSet<String>();
        // 1) 目录 jar 中扫描
        File dir = new File(driverDir);
        if (dir.exists() && dir.isDirectory()) {
            File[] jars = dir.listFiles();
            if (jars != null) {
                for (File jar : jars) {
                    if (!jar.getName().toLowerCase().endsWith(".jar")) continue;
                    for (String cls : scanJar(jar)) found.add(cls);
                }
            }
        }
        // 2) 内置已知驱动
        List<Map<String, String>> list = new ArrayList<Map<String, String>>();
        for (Map.Entry<String, String> e : KNOWN_DRIVERS.entrySet()) {
            Map<String, String> m = new HashMap<String, String>();
            m.put("label", e.getKey());
            m.put("clazz", e.getValue());
            m.put("available", String.valueOf(isClassAvailable(e.getValue())));
            list.add(m);
        }
        // 3) 扫描到的额外驱动
        for (String cls : found) {
            if (KNOWN_DRIVERS.containsValue(cls)) continue;
            Map<String, String> m = new HashMap<String, String>();
            m.put("label", cls.substring(cls.lastIndexOf('.') + 1));
            m.put("clazz", cls);
            m.put("available", "true");
            list.add(m);
        }
        return list;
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
        URL[] arr = urls.toArray(new URL[urls.size()]);
        return new URLClassLoader(arr, Thread.currentThread().getContextClassLoader());
    }

    /** 加载驱动类并建立连接 */
    public Connection getConnection(String driverClass, String url, String username, String password) throws Exception {
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try {
            ClassLoader cl = buildClassLoader();
            Thread.currentThread().setContextClassLoader(cl);
            Class<?> clazz = Class.forName(driverClass, true, cl);
            Driver driver = (Driver) clazz.newInstance();
            java.util.Properties props = new java.util.Properties();
            if (username != null) props.put("user", username);
            if (password != null) props.put("password", password);
            return driver.connect(url, props);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }

    // ==================== 私有 ====================

    private boolean isClassAvailable(String clazz) {
        try { Class.forName(clazz); return true; } catch (Throwable t) { return false; }
    }

    /** 从 jar 的 META-INF/services/java.sql.Driver 读取驱动类名；无则跳过 */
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
