package com.weixuan.reports.archive;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.web.context.WebServerInitializedEvent;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.util.StreamUtils;

import com.weixuan.reports.service.DatasourceService;
import com.weixuan.reports.service.DbStoreService;
import com.weixuan.reports.service.MetaStoreService;
import com.weixuan.reports.utils.ApiClient;

/**
 * 内置档案报表自动配置。
 *
 * <p>默认数据实现使用 @ConditionalOnMissingBean 注册：
 * 外部工程只要声明自己的 {@link ArchiveDataProvider} Bean，就会自动替换默认实现。</p>
 *
 * @author weixuan
 */
@Configuration(proxyBeanMethods = false)
@Import({ ArchiveController.class, ArchiveDictController.class })
public class ArchiveAutoConfiguration {

    private static final Logger LOG = LoggerFactory.getLogger(ArchiveAutoConfiguration.class);

    @Bean
    @ConditionalOnMissingBean(ArchiveDataProvider.class)
    public ArchiveDataProvider archiveDataProvider(MetaStoreService metaStore) {
        return new DefaultArchiveDataProvider(metaStore);
    }

    @Bean
    public ArchiveDictionaryService archiveDictionaryService(
            MetaStoreService metaStore,
            DatasourceService datasourceService,
            ObjectProvider<ArchiveDictionaryProvider> providers) {
        // 没有外部实现时必须得到空列表。直接注入 List 会在一个实现都没有时启动失败。
        List<ArchiveDictionaryProvider> list = providers.orderedStream()
                .filter(provider -> provider != null)
                .collect(Collectors.toList());
        return new ArchiveDictionaryService(metaStore, datasourceService, list);
    }

    @Bean(name = ArchiveReportDataBean.BEAN_NAME)
    public ArchiveReportDataBean weixuanArchiveData(ArchiveDataProvider archiveDataProvider,
                                                    ArchiveDictionaryService archiveDictionaryService) {
        return new ArchiveReportDataBean(archiveDataProvider, archiveDictionaryService);
    }

    /**
     * 把 6 个内置档案报表按中文名写入数据库（已存在则跳过），
     * 使外部系统按 {@code db:文件目录.weixuan.xml} 这类名称即可打开报表。
     * 文件存储模式（weixuan.storage.type=file）不使用数据库，跳过初始化。
     */
    @Bean
    public ApplicationRunner weixuanArchiveReportInitializer(
            final DbStoreService store,
            @Value("${weixuan.storage.type:db}") final String storageType) {
        return new ApplicationRunner() {
            @Override
            public void run(ApplicationArguments args) {
                if ("file".equalsIgnoreCase(storageType)) {
                    return;
                }
                for (ArchiveReportType type : ArchiveReportType.values()) {
                    String name = type.getTitle() + ".weixuan.xml";
                    try {
                        if (store.loadReport(name) != null) {
                            continue;
                        }
                        Resource resource = new ClassPathResource(type.getTemplate());
                        if (!resource.exists()) {
                            LOG.warn("内置档案报表模板不存在：{}", type.getTemplate());
                            continue;
                        }
                        String content = StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
                        store.saveReport(name, content, "builtin");
                        LOG.info("已初始化内置档案报表：{}", name);
                    } catch (Exception e) {
                        LOG.warn("初始化内置档案报表失败：{}，原因：{}", name, e.getMessage());
                    }
                }
            }
        };
    }

    /** 把当前服务地址注入 API 客户端，内置模板中的相对接口路径才能正常请求 */
    @Bean
    public ApplicationListener<WebServerInitializedEvent> weixuanApiBaseUrlListener() {
        return event -> {
            String contextPath = "";
            if (event.getApplicationContext() instanceof ServletWebServerApplicationContext) {
                contextPath = ((ServletWebServerApplicationContext) event.getApplicationContext())
                        .getServletContext().getContextPath();
            }
            ApiClient.setBaseUrl("http://127.0.0.1:" + event.getWebServer().getPort() + contextPath);
        };
    }
}
