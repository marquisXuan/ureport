package com.weixuan.reports.archive;

import java.util.Map;

/**
 * 档案字典扩展点。
 *
 * <p>密级、保管期限、保密期限在业务系统里通常是字典编码。
 * 外部工程声明本接口的 Bean 后，报表渲染会优先向它要字典；
 * 某个字典返回 {@code null} 时，再使用「字典配置」里的本地条目或外部接口。
 * 可以声明多个实现，按 Spring {@code @Order} 从前到后询问，先返回非 null 的生效。</p>
 *
 * @author weixuan
 */
public interface ArchiveDictionaryProvider {

    /**
     * 加载一份档案字典。
     *
     * @param dictCode   字典配置页上的编码。预置的是 {@code secrecyLevel}、{@code secrecyPeriod}、
     *                   {@code retentionPeriod}，页面上新增的字典用它自己的编码
     * @param parameters 本次报表的查询参数。外部字典若按门类或全宗区分，可从这里读取
     * @return 编码到显示名称。返回 {@code null} 表示不接管该字典，继续使用字典配置；
     *         返回空 Map 表示已经接管、但当前没有条目，不再回退到本地配置
     */
    Map<String, String> load(String dictCode, Map<String, Object> parameters);
}
