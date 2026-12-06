package com.weixuan.reports.archive;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 内置模板使用的 Bean 数据集门面。
 *
 * <p>模板通过 {@code bean="weixuanArchiveData"} 调用本 Bean，
 * 由本 Bean 再委派给当前容器中的 {@link ArchiveDataProvider}。
 * 外部系统替换 Provider 后，模板无需修改。</p>
 *
 * @author weixuan
 */
public class ArchiveReportDataBean {

    /** 模板中使用的 Bean 名称 */
    public static final String BEAN_NAME = "weixuanArchiveData";

    private final ArchiveDataProvider provider;
    private final ArchiveDictionaryService dictionaryService;

    public ArchiveReportDataBean(ArchiveDataProvider provider, ArchiveDictionaryService dictionaryService) {
        this.provider = provider;
        this.dictionaryService = dictionaryService;
    }

    /**
     * Bean 数据集入口，方法签名与报表引擎 BeanDatasetDefinition 保持一致。
     *
     * @param datasourceName 数据源名称（模板中定义，可忽略）
     * @param datasetName    数据集名称，对应 {@link ArchiveReportType#getCode()}
     * @param parameters     报表参数
     * @return 供报表引擎展开的数据行
     */
    public List<Map<String, Object>> loadDataset(String datasourceName,
                                                 String datasetName,
                                                 Map<String, Object> parameters) {
        ArchiveReportType type = ArchiveReportType.fromCode(datasetName);
        ArchiveReportData data = provider.load(type, parameters);
        Map<String, Object> header = data.getHeader();
        List<Map<String, Object>> rows = data.getRows();

        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                Map<String, Object> merged = new LinkedHashMap<String, Object>(header);
                if (row != null) {
                    merged.putAll(row);
                }
                result.add(merged);
            }
        }
        if (result.isEmpty()) {
            result.add(new LinkedHashMap<String, Object>(header));
        }
        if (dictionaryService != null) {
            dictionaryService.apply(result, parameters);
        }
        markGroupEnds(result, type);
        return result;
    }

    /** 标记除最后一组外的组末行，供模板在案卷或盒之间强制分页。 */
    private void markGroupEnds(List<Map<String, Object>> rows, ArchiveReportType type) {
        String groupProperty;
        if (type == ArchiveReportType.VOLUME_CATALOG
                || type == ArchiveReportType.BACKUP_NOTE
                || type == ArchiveReportType.SPINE_LABEL
                || type == ArchiveReportType.COVER_LABEL) {
            groupProperty = "volumeNo";
        } else if (type == ArchiveReportType.BOX_CATALOG) {
            groupProperty = "boxNo";
        } else {
            return;
        }

        Map<Object, Integer> lastRowIndexes = new LinkedHashMap<Object, Integer>();
        for (int i = 0; i < rows.size(); i++) {
            lastRowIndexes.put(rows.get(i).get(groupProperty), i);
        }
        int groupIndex = 0;
        for (Integer rowIndex : lastRowIndexes.values()) {
            groupIndex++;
            if (groupIndex < lastRowIndexes.size()) {
                rows.get(rowIndex).put("_archiveGroupEnd", Boolean.TRUE);
            }
        }
    }
}
