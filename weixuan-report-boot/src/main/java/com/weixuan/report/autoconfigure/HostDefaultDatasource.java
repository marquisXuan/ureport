package com.weixuan.report.autoconfigure;

import java.sql.Connection;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.springframework.beans.factory.ObjectProvider;

import com.weixuan.reports.definition.datasource.BuildinDatasource;

/**
 * 「项目默认数据源」——直接复用宿主工程已配置好的主 DataSource
 * （spring.datasource，或 dynamic-datasource 的 primary 数据源）。
 *
 * <p>报表作为 starter 被其它项目引用时，宿主项目必然已经带有数据库连接池和
 * JDBC 驱动，因此这类数据源既不需要往 drivers 目录放 jar，也不需要填写
 * 驱动类名、JDBC URL、用户名和密码。注册成 {@link BuildinDatasource} 后，
 * 设计器取数（Utils.getBuildinConnection）与报表运行时
 * （BuildinDatasourceDefinition）都会自动命中它。</p>
 *
 * <p>注意：拿连接时才会真正解析 DataSource，避免容器刷新早期
 * 触发宿主数据源的初始化。</p>
 *
 * @author weixuan
 */
public class HostDefaultDatasource implements BuildinDatasource {

    /** 数据源配置与报表定义中使用的固定名称，前端需与此保持一致 */
    public static final String NAME = "项目默认数据源";

    private final ObjectProvider<DataSource> dataSources;

    public HostDefaultDatasource(ObjectProvider<DataSource> dataSources) {
        this.dataSources = dataSources;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Connection getConnection() {
        DataSource dataSource;
        try {
            dataSource = dataSources.getIfAvailable();
        } catch (Exception e) {
            throw new IllegalStateException("无法获取宿主主 DataSource：" + e.getMessage(), e);
        }
        if (dataSource == null) {
            throw new IllegalStateException(
                    "未找到宿主主 DataSource，无法使用「项目默认数据源」，请配置 spring.datasource.*");
        }
        try {
            return dataSource.getConnection();
        } catch (SQLException e) {
            throw new IllegalStateException("获取「项目默认数据源」连接失败：" + e.getMessage(), e);
        }
    }
}
