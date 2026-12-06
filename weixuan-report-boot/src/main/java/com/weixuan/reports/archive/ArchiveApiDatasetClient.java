package com.weixuan.reports.archive;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.weixuan.reports.service.MetaStoreService;
import com.weixuan.reports.utils.ApiClient;

/**
 * 按约定名称从「数据集管理」读取 API 数据集并发起请求。
 *
 * <p>数据集可以只覆盖 URL / 方法 / 请求体 / JSON 路径，其余配置继承所属 API 数据源；
 * URL、请求头、请求体中支持 ${参数名} 占位符。
 * GET 会把参数 Map 中尚未写入 URL 的项追加为查询串。</p>
 *
 * @author weixuan
 */
final class ArchiveApiDatasetClient {

    private final MetaStoreService metaStore;

    ArchiveApiDatasetClient(MetaStoreService metaStore) {
        this.metaStore = metaStore;
    }

    @SuppressWarnings("unchecked")
    List<Map<String, Object>> fetch(String datasetName, Map<String, Object> parameters) {
        Map<String, Object> dataset = findDataset(datasetName);
        if (dataset == null) {
            // null 表示未配置外部数据集，由默认实现提供演示数据；已配置但无数据仍返回空列表。
            return null;
        }
        return execute(dataset, parameters);
    }

    /**
     * 按一份 API 数据集定义发起请求。字典配置会组装同样结构的定义后调用这里。
     */
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> execute(Map<String, Object> dataset, Map<String, Object> parameters) {
        if (dataset == null) {
            throw new ArchiveDataException("API 数据集不能为空");
        }
        String datasetName = firstText(str(dataset.get("name")), "外部接口");
        Map<String, Object> datasource = findDatasource(str(dataset.get("datasourceId")));
        String datasetType = str(dataset.get("type"));
        String datasourceType = datasource == null ? null : str(datasource.get("type"));
        if (!"api".equalsIgnoreCase(datasetType) && !"api".equalsIgnoreCase(datasourceType)) {
            throw new ArchiveDataException("数据集 [" + datasetName + "] 不是 API 数据集");
        }

        String url = firstText(str(dataset.get("url")),
                datasource == null ? null : str(datasource.get("url")));
        if (isBlank(url)) {
            throw new ArchiveDataException("API 数据集 [" + datasetName + "] 未配置接口地址");
        }
        String method = firstText(str(dataset.get("method")),
                datasource == null ? null : str(datasource.get("method")), "GET");
        String contentType = firstText(str(dataset.get("contentType")),
                datasource == null ? null : str(datasource.get("contentType")), "application/json");
        String body = firstText(str(dataset.get("body")),
                datasource == null ? null : str(datasource.get("body")));
        String jsonPath = firstText(str(dataset.get("jsonPath")),
                datasource == null ? null : str(datasource.get("jsonPath")));

        Map<String, String> headers = new LinkedHashMap<String, String>();
        if (datasource != null) {
            mergeHeaders(headers, datasource.get("headers"));
        }
        mergeHeaders(headers, dataset.get("headers"));

        Map<String, Object> requestParams = new LinkedHashMap<String, Object>();
        if (datasource != null) {
            mergeUrlParams(requestParams, datasource.get("urlParams"));
        }
        if (parameters != null) {
            requestParams.putAll(parameters);
        }

        try {
            List<?> list = ApiClient.request(url, method, contentType, body, headers, jsonPath, requestParams);
            List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
            if (list != null) {
                for (Object item : list) {
                    if (item instanceof Map) {
                        rows.add((Map<String, Object>) item);
                    }
                }
            }
            return rows;
        } catch (Exception e) {
            throw new ArchiveDataException("调用 API 数据集 [" + datasetName + "] 失败：" + e.getMessage(), e);
        }
    }

    private Map<String, Object> findDataset(String name) {
        List<Map<String, Object>> datasets = metaStore.listDatasets();
        if (datasets == null) {
            return null;
        }
        for (Map<String, Object> item : datasets) {
            if (item != null && name.equalsIgnoreCase(str(item.get("name")))) {
                return item;
            }
        }
        return null;
    }

    private Map<String, Object> findDatasource(String id) {
        if (isBlank(id)) {
            return null;
        }
        List<Map<String, Object>> datasources = metaStore.listDatasources();
        if (datasources == null) {
            return null;
        }
        for (Map<String, Object> item : datasources) {
            if (item != null && id.equals(str(item.get("id")))) {
                return item;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private void mergeHeaders(Map<String, String> target, Object raw) {
        if (raw instanceof Map) {
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) raw).entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    target.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
                }
            }
        } else if (raw instanceof List) {
            for (Object item : (List<Object>) raw) {
                if (!(item instanceof Map)) {
                    continue;
                }
                Map<String, Object> header = (Map<String, Object>) item;
                String name = str(header.get("name"));
                if (!isBlank(name)) {
                    target.put(name, str(header.get("value")) == null ? "" : str(header.get("value")));
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void mergeUrlParams(Map<String, Object> target, Object raw) {
        if (!(raw instanceof List)) {
            return;
        }
        for (Object item : (List<Object>) raw) {
            if (!(item instanceof Map)) {
                continue;
            }
            Map<String, Object> param = (Map<String, Object>) item;
            String name = str(param.get("name"));
            if (!isBlank(name) && !target.containsKey(name)) {
                target.put(name, param.get("value") == null ? "" : param.get("value"));
            }
        }
    }

    private static String firstText(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (!isBlank(value)) {
                return value;
            }
        }
        return null;
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().length() == 0;
    }
}
