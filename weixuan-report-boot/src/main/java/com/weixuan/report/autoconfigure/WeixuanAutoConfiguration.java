package com.weixuan.report.autoconfigure;

import java.sql.SQLException;
import java.util.Collection;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.ImportResource;
import org.springframework.context.annotation.PropertySource;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

import com.weixuan.reports.Utils;
import com.weixuan.reports.archive.ArchiveAutoConfiguration;
import com.weixuan.reports.config.JacksonConfig;
import com.weixuan.reports.definition.datasource.BuildinDatasource;
import com.weixuan.reports.definition.datasource.JdbcDatasourceDefinition;
import com.weixuan.reports.config.StorageModeConfig;
import com.weixuan.reports.config.WeixuanWebConfig;
import com.weixuan.reports.provider.DatabaseReportProvider;
import com.weixuan.reports.service.CryptoService;
import com.weixuan.reports.service.DatasourceService;
import com.weixuan.reports.service.DbSchema;
import com.weixuan.reports.service.DbStoreService;
import com.weixuan.reports.service.DesignerService;
import com.weixuan.reports.service.DriverService;
import com.weixuan.reports.service.EnterpriseStoreService;
import com.weixuan.reports.service.ExportService;
import com.weixuan.reports.service.MetaStoreService;
import com.weixuan.reports.service.MiscService;
import com.weixuan.reports.service.PreviewCacheService;
import com.weixuan.reports.service.PreviewService;
import com.weixuan.reports.web.DatasourceController;
import com.weixuan.reports.web.DesignerController;
import com.weixuan.reports.web.EnterpriseController;
import com.weixuan.reports.web.ExportController;
import com.weixuan.reports.web.MetaController;
import com.weixuan.reports.web.MiscController;
import com.weixuan.reports.web.PreviewController;

/**
 * 薇轩报表自动配置。
 *
 * <p>项目 A 在自己的 Spring Boot 启动类所在工程引入 weixuan-report-boot 依赖后，
 * 无需依赖本工程的 WeixuanApplication，也无需手工 import XML：
 * 本类通过 spring.factories 自动生效，注册引擎 Bean、业务 Service 和 REST Controller。
 * REST 接口自动使用宿主项目的 server.port 与 context-path，
 * 前缀可用 weixuan.api-prefix 调整。</p>
 *
 * <p>元数据 JDBC 直接使用宿主的主 DataSource（spring.datasource 或 dynamic-datasource
 * 的 primary 数据源），不需要任何 weixuan.* 的 JDBC 配置。</p>
 *
 * @author weixuan
 */
@Configuration
@PropertySource("classpath:weixuan-report-defaults.properties")
@ImportResource(locations = {
        "classpath:weixuan-core-context.xml",
        "classpath:weixuan-font-context.xml"
})
@Import({
        ArchiveAutoConfiguration.class,
        JacksonConfig.class,
        StorageModeConfig.class,
        WeixuanWebConfig.class,

        DatabaseReportProvider.class,

        CryptoService.class,
        DatasourceService.class,
        DbSchema.class,
        DbStoreService.class,
        DesignerService.class,
        DriverService.class,
        EnterpriseStoreService.class,
        ExportService.class,
        MetaStoreService.class,
        MiscService.class,
        PreviewCacheService.class,
        PreviewService.class,

        DatasourceController.class,
        DesignerController.class,
        EnterpriseController.class,
        ExportController.class,
        MetaController.class,
        MiscController.class,
        PreviewController.class
})
public class WeixuanAutoConfiguration {

    static {
        // core 的 weixuan.properties 默认指向 /WEB-INF；嵌入运行时改为工作目录。
        // 宿主项目显式配置 system property 时优先。
        if (System.getProperty("weixuan.fileStoreDir") == null) {
            System.setProperty("weixuan.fileStoreDir", "./weixuan-files");
        }
    }

    /**
     * 报表元数据 JdbcTemplate，直接使用宿主的主 DataSource
     * （spring.datasource 或 dynamic-datasource 的 primary 数据源）。
     * 不需要任何 weixuan.* 的 JDBC 配置。
     */
    @Bean(name = "weixuanJdbcTemplate")
    public JdbcTemplate weixuanJdbcTemplate(ObjectProvider<DataSource> dataSources) {
        DataSource dataSource = dataSources.getIfAvailable();
        if (dataSource == null) {
            throw new IllegalStateException("未找到主 DataSource，请配置 spring.datasource.*");
        }
        return new JdbcTemplate(dataSource);
    }

    /**
     * 「项目默认数据源」：复用宿主主 DataSource，不需要驱动 jar / URL / 账号密码。
     * 以 BuildinDatasource Bean 的形式暴露，设计器与报表运行时按名称即可命中。
     */
    @Bean
    public HostDefaultDatasource weixuanHostDefaultDatasource(ObjectProvider<DataSource> dataSources) {
        return new HostDefaultDatasource(dataSources);
    }

    /**
     * Utils 只在 setApplicationContext 时收集一次 BuildinDatasource Bean，
     * 这里补一次注册（按名称去重），避免收集时机早于本配置类时漏掉默认数据源。
     */
    @Bean
    public InitializingBean weixuanHostDatasourceRegistrar(ApplicationContext applicationContext) {
        return () -> {
            try {
                Collection<BuildinDatasource> all = Utils.getBuildinDatasources();
                if (all == null) {
                    applicationContext.getBean(Utils.class);
                    all = Utils.getBuildinDatasources();
                }
                if (all == null) return;
                for (BuildinDatasource exists : all) {
                    if (HostDefaultDatasource.NAME.equals(exists.name())) return;
                }
                all.add(applicationContext.getBean(HostDefaultDatasource.class));
            } catch (Exception ignore) {
                // 宿主自定义了 Utils 收集逻辑时忽略，设计器侧另有兜底
            }
        };
    }

    /**
     * 报表运行时的「项目默认数据源」兜底：报表定义里 JDBC 数据源若没有写
     * url / driver（私有数据集路径会生成这种定义），就用宿主主 DataSource 取连接，
     * 避免再要求用户放驱动 jar 或补连接串。
     */
    @Bean
    public InitializingBean weixuanDefaultJdbcConnectionProvider(ObjectProvider<DataSource> dataSources) {
        return () -> JdbcDatasourceDefinition.setDefaultConnectionProvider(() -> {
            DataSource ds = dataSources.getIfAvailable();
            if (ds == null) {
                throw new IllegalStateException("未找到宿主主 DataSource，请配置 spring.datasource.*");
            }
            try {
                return ds.getConnection();
            } catch (SQLException e) {
                throw new IllegalStateException("获取项目默认数据源连接失败：" + e.getMessage(), e);
            }
        });
    }
}
