package com.weixuan.reports.service.dto;

/**
 * 数据源连接参数（替代原 buildConnection(req) 的 6 个 req.getParameter）
 *
 * @author weixuan
 */
public class ConnectionParam {
    private String type;       // jdbc / buildin
    private String driver;
    private String url;
    private String username;
    private String password;
    private String name;       // 内置数据源名称
    private String sql;
    private String parameters; // JSON 数组字符串
    private boolean customDriver; // 兼容旧配置：是否强制使用驱动目录中的 JDBC 驱动
    private boolean useDefault;   // 是否复用宿主项目的主 DataSource（项目默认数据源）

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getDriver() { return driver; }
    public void setDriver(String driver) { this.driver = driver; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSql() { return sql; }
    public void setSql(String sql) { this.sql = sql; }
    public String getParameters() { return parameters; }
    public void setParameters(String parameters) { this.parameters = parameters; }
    public boolean isCustomDriver() { return customDriver; }
    public void setCustomDriver(boolean customDriver) { this.customDriver = customDriver; }
    public boolean isUseDefault() { return useDefault; }
    public void setUseDefault(boolean useDefault) { this.useDefault = useDefault; }
}
