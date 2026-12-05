package com.weixuan.reports.archive;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.weixuan.reports.service.MetaStoreService;

/**
 * 档案报表数据默认实现：按约定名称读取 API 数据集并归一化字段。
 *
 * <p>约定数据集名称见 {@link ArchiveReportType#getDatasetName()}。
 * 外部系统声明自己的 {@link ArchiveDataProvider} Bean 后，本实现自动失效。</p>
 *
 * @author weixuan
 */
public class DefaultArchiveDataProvider implements ArchiveDataProvider {

    private final ArchiveApiDatasetClient datasetClient;

    public DefaultArchiveDataProvider(MetaStoreService metaStore) {
        this.datasetClient = new ArchiveApiDatasetClient(metaStore);
    }

    @Override
    public ArchiveReportData load(ArchiveReportType type, Map<String, Object> parameters) {
        Map<String, Object> params = parameters == null
                ? new LinkedHashMap<String, Object>()
                : new LinkedHashMap<String, Object>(parameters);
        List<Map<String, Object>> rawRows = datasetClient.fetch(type.getDatasetName(), params);
        List<Map<String, Object>> rows = normalizeRows(rawRows == null ? demoRows(type) : rawRows);

        switch (type) {
            case FILE_CATALOG:
                return new ArchiveReportData(new LinkedHashMap<String, Object>(), rows);
            case VOLUME_CATALOG:
                return new ArchiveReportData(header(params, rows, "volumeNo", "volumeTitle"), rows);
            case BOX_CATALOG:
                return new ArchiveReportData(header(params, rows, "boxNo", "boxName"), rows);
            default:
                Map<String, Object> header = ArchiveFieldMapper.normalize(params);
                for (Map<String, Object> row : rows) {
                    Map<String, Object> merged = new LinkedHashMap<String, Object>(header);
                    merged.putAll(row);
                    if (type == ArchiveReportType.SPINE_LABEL) {
                        // 脊背签的「案卷号 / 盒号」共用一个位置
                        fillIfEmpty(row, "volumeNo", merged.get("boxNo"));
                    } else if (type == ArchiveReportType.COVER_LABEL) {
                        // 每个案卷单独补齐档号，避免多案卷时都沿用第一卷
                        fillIfEmpty(row, "archiveNo", composeArchiveNo(merged));
                    }
                }
                return new ArchiveReportData(header, rows);
        }
    }

    /** 未配置外部 API 数据集时，提供可直接预览的演示数据。 */
    private List<Map<String, Object>> demoRows(ArchiveReportType type) {
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        switch (type) {
            case FILE_CATALOG:
                rows.add(row(
                        "serialNo", 1, "archiveNo", "QZ001-WS-2026-0001",
                        "docNo", "薇轩办〔2026〕1号", "responsible", "综合办公室",
                        "title", "关于开展2026年度档案整理工作的通知", "date", "2026-01-15",
                        "secrecyLevel", "非密", "secrecyPeriod", "",
                        "retentionPeriod", "永久", "pageCount", 6, "remark", "默认演示数据"));
                rows.add(row(
                        "serialNo", 2, "archiveNo", "QZ001-WS-2026-0002",
                        "docNo", "薇轩办〔2026〕2号", "responsible", "综合办公室",
                        "title", "2026年度工作总结及下一步工作计划", "date", "2026-02-20",
                        "secrecyLevel", "秘密", "secrecyPeriod", "10年",
                        "retentionPeriod", "30年", "pageCount", 18, "remark", "涉密展示演示数据"));
                break;
            case VOLUME_CATALOG:
                rows.add(row(
                        "volumeNo", "WS-2026-0001", "volumeTitle", "综合办公室2026年度行政管理文件",
                        "serialNo", 1, "inVolumeNo", 1, "docNo", "薇轩办〔2026〕1号",
                        "responsible", "综合办公室", "title", "关于开展2026年度档案整理工作的通知",
                        "date", "2026-01-15", "pageNo", "1-6",
                        "secrecyLevel", "非密", "secrecyPeriod", "", "remark", "默认演示数据"));
                rows.add(row(
                        "volumeNo", "WS-2026-0001", "volumeTitle", "综合办公室2026年度行政管理文件",
                        "serialNo", 2, "inVolumeNo", 2, "docNo", "薇轩办〔2026〕2号",
                        "responsible", "综合办公室", "title", "2026年度工作总结及下一步工作计划",
                        "date", "2026-02-20", "pageNo", "7-24",
                        "secrecyLevel", "秘密", "secrecyPeriod", "10年", "remark", "涉密展示演示数据"));
                rows.add(row(
                        "volumeNo", "WS-2026-0002", "volumeTitle", "财务部2026年度预算管理文件",
                        "serialNo", 3, "inVolumeNo", 1, "docNo", "薇轩财〔2026〕1号",
                        "responsible", "财务部", "title", "关于编制2026年度部门预算的通知",
                        "date", "2026-03-10", "pageNo", "1-8",
                        "secrecyLevel", "非密", "secrecyPeriod", "", "remark", "第二案卷演示数据"));
                break;
            case BOX_CATALOG:
                rows.add(row(
                        "boxNo", "H-2026-001", "boxName", "2026年度行政管理档案（一）",
                        "serialNo", 1, "inVolumeNo", 1, "docNo", "薇轩办〔2026〕1号",
                        "responsible", "综合办公室", "title", "关于开展2026年度档案整理工作的通知",
                        "date", "2026-01-15", "pageNo", "1-6",
                        "secrecyLevel", "非密", "secrecyPeriod", "", "remark", "默认演示数据"));
                rows.add(row(
                        "boxNo", "H-2026-001", "boxName", "2026年度行政管理档案（一）",
                        "serialNo", 2, "inVolumeNo", 2, "docNo", "薇轩办〔2026〕2号",
                        "responsible", "综合办公室", "title", "2026年度工作总结及下一步工作计划",
                        "date", "2026-02-20", "pageNo", "7-24",
                        "secrecyLevel", "秘密", "secrecyPeriod", "10年", "remark", "涉密展示演示数据"));
                rows.add(row(
                        "boxNo", "H-2026-002", "boxName", "2026年度财务管理档案（二）",
                        "serialNo", 3, "inVolumeNo", 1, "docNo", "薇轩财〔2026〕1号",
                        "responsible", "财务部", "title", "关于编制2026年度部门预算的通知",
                        "date", "2026-03-10", "pageNo", "1-8",
                        "secrecyLevel", "非密", "secrecyPeriod", "", "remark", "第二盒演示数据"));
                break;
            case BACKUP_NOTE:
                rows.add(row(
                        "fileCount", 12, "totalPages", 126,
                        "startDate", "2026-01-01", "endDate", "2026-11-30",
                        "retentionPeriod", "30年", "secrecyLevel", "秘密",
                        "archiveUnit", "综合办公室", "volumeNo", "WS-2026-0001",
                        "creator", "张敏", "creatorDate", "2026-11-30",
                        "inspector", "李强", "inspectorDate", "2026-12-01",
                        "reviewer", "王芳", "reviewerDate", "2026-12-02",
                        "receiver", "赵磊", "receiverDate", "2026-12-03"));
                rows.add(row(
                        "fileCount", 8, "totalPages", 80,
                        "startDate", "2026-03-01", "endDate", "2026-10-31",
                        "retentionPeriod", "30年", "secrecyLevel", "非密",
                        "archiveUnit", "财务部", "volumeNo", "WS-2026-0002",
                        "creator", "刘洋", "creatorDate", "2026-10-31",
                        "inspector", "李强", "inspectorDate", "2026-11-01",
                        "reviewer", "王芳", "reviewerDate", "2026-11-02",
                        "receiver", "赵磊", "receiverDate", "2026-11-03"));
                break;
            case SPINE_LABEL:
                rows.add(row(
                        "fondsNo", "QZ001", "catalogNo", "WS", "volumeNo", "0001",
                        "year", "2026", "retentionPeriod", "30年", "secrecyLevel", "秘密",
                        "startEndItemNo", "1—12", "volumeTitle", "综合行政管理文件"));
                rows.add(row(
                        "fondsNo", "QZ001", "catalogNo", "WS", "volumeNo", "0002",
                        "year", "2026", "retentionPeriod", "30年", "secrecyLevel", "非密",
                        "startEndItemNo", "1—8", "volumeTitle", "财务预算管理文件"));
                break;
            case COVER_LABEL:
                rows.add(row(
                        "fondsName", "薇轩软件工作室", "categoryName", "文书档案",
                        "volumeTitle", "综合行政管理文件", "startDate", "2026-01-01",
                        "endDate", "2026-11-30", "retentionPeriod", "30年",
                        "fileCount", 12, "totalPages", 126,
                        "fondsNo", "QZ001", "catalogNo", "WS", "year", "2026", "volumeNo", "0001",
                        "secrecyLevel", "秘密", "secrecyPeriod", "10年"));
                rows.add(row(
                        "fondsName", "薇轩软件工作室", "categoryName", "文书档案",
                        "volumeTitle", "财务预算管理文件", "startDate", "2026-03-01",
                        "endDate", "2026-10-31", "retentionPeriod", "30年",
                        "fileCount", 8, "totalPages", 80,
                        "fondsNo", "QZ001", "catalogNo", "WS", "year", "2026", "volumeNo", "0002",
                        "secrecyLevel", "非密", "secrecyPeriod", ""));
                break;
            default:
                break;
        }
        return rows;
    }

    private Map<String, Object> row(Object... keyValues) {
        Map<String, Object> row = new LinkedHashMap<String, Object>();
        for (int i = 0; i < keyValues.length; i += 2) {
            row.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return row;
    }

    private void fillIfEmpty(Map<String, Object> header, String key, Object value) {
        if (isEmpty(header.get(key)) && !isEmpty(value)) {
            header.put(key, value);
        }
    }

    private String composeArchiveNo(Map<String, Object> header) {
        String[] parts = { "fondsNo", "catalogNo", "year", "volumeNo" };
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            Object value = header.get(part);
            if (isEmpty(value)) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append('-');
            }
            builder.append(String.valueOf(value).trim());
        }
        return builder.toString();
    }

    private List<Map<String, Object>> normalizeRows(List<Map<String, Object>> rawRows) {
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        if (rawRows == null) {
            return rows;
        }
        for (int i = 0; i < rawRows.size(); i++) {
            Map<String, Object> row = ArchiveFieldMapper.normalize(rawRows.get(i));
            if (row.get("serialNo") == null || String.valueOf(row.get("serialNo")).trim().length() == 0) {
                row.put("serialNo", i + 1);
            }
            rows.add(row);
        }
        return rows;
    }

    /** 列表类报表的表头：优先取查询参数，其次取第一行数据 */
    private Map<String, Object> header(Map<String, Object> params,
                                       List<Map<String, Object>> rows,
                                       String... keys) {
        Map<String, Object> normalizedParams = ArchiveFieldMapper.normalize(params);
        Map<String, Object> header = new LinkedHashMap<String, Object>();
        Map<String, Object> firstRow = rows.isEmpty() ? null : rows.get(0);
        for (String key : keys) {
            Object value = normalizedParams.get(key);
            if (isEmpty(value) && firstRow != null) {
                value = firstRow.get(key);
            }
            header.put(key, value);
        }
        return header;
    }

    private static boolean isEmpty(Object value) {
        return value == null || String.valueOf(value).trim().length() == 0;
    }
}
