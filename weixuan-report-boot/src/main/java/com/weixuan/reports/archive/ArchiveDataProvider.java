package com.weixuan.reports.archive;

import java.util.Map;

/**
 * 内置档案报表数据扩展点。
 *
 * <p>默认实现 {@link DefaultArchiveDataProvider} 会按约定名称读取
 * 「数据集管理」中配置的 API 数据集。外部系统只需要在自己的 Spring 工程中声明一个
 * 该类型的 Bean，默认实现就会自动失效（@ConditionalOnMissingBean），
 * 内置模板与 REST 接口无需任何改动即可使用外部实现。</p>
 *
 * @author weixuan
 */
public interface ArchiveDataProvider {

    /**
     * 加载指定类型的档案报表数据。
     *
     * @param type       报表类型
     * @param parameters 报表参数（URL 参数或查询表单参数）
     * @return 表头字段与明细行
     */
    ArchiveReportData load(ArchiveReportType type, Map<String, Object> parameters);
}
