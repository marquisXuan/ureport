package com.weixuan.reports.definition.datasource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.weixuan.reports.build.Dataset;
import com.weixuan.reports.definition.dataset.DatasetDefinition;
import com.weixuan.reports.exception.ReportComputeException;
import com.weixuan.reports.utils.ApiClient;

/**
 * API 数据源定义：通过 HTTP 接口取数，返回 JSON 数组转换为 Dataset。
 * URL / 请求头 / 请求体均支持 ${参数名} 占位符。
 * GET 还会把报表参数 Map 中尚未写入 URL 的项追加为查询串。
 *
 * @author weixuan
 */
public class ApiDatasourceDefinition implements DatasourceDefinition {
    private String name;
    private String url;
    private String method = "GET";
    private String contentType = "application/json";
    private String body;
    private Map<String, String> headers = new HashMap<String, String>();
    private String jsonPath;
    private List<DatasetDefinition> datasets = new ArrayList<DatasetDefinition>();

    /** 由本数据源配置构建所有数据集 */
    public List<Dataset> buildDatasets(Map<String, Object> parameters) {
        if (datasets == null || datasets.isEmpty()) return null;
        List<Dataset> list = new ArrayList<Dataset>();
        for (DatasetDefinition def : datasets) {
            ApiDatasetDefinition ds = (ApiDatasetDefinition) def;
            String url = ds.getUrl() != null && ds.getUrl().trim().length() > 0 ? ds.getUrl() : this.url;
            String method = ds.getMethod() != null ? ds.getMethod() : this.method;
            String contentType = ds.getContentType() != null ? ds.getContentType() : this.contentType;
            String body = ds.getBody() != null ? ds.getBody() : this.body;
            String jsonPath = ds.getJsonPath() != null ? ds.getJsonPath() : this.jsonPath;
            // 请求头：数据源级别 + 数据集级别合并
            Map<String, String> allHeaders = new HashMap<String, String>();
            if (this.headers != null) allHeaders.putAll(this.headers);
            if (ds.getHeaders() != null) allHeaders.putAll(ds.getHeaders());
            try {
                List<?> data = ApiClient.request(url, method, contentType, body, allHeaders, jsonPath, parameters);
                list.add(new Dataset(ds.getName(), data));
            } catch (Exception e) {
                throw new ReportComputeException("API dataset [" + ds.getName() + "] request failed: " + e.getMessage());
            }
        }
        return list;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public Map<String, String> getHeaders() { return headers; }
    public void setHeaders(Map<String, String> headers) { this.headers = headers; }
    public String getJsonPath() { return jsonPath; }
    public void setJsonPath(String jsonPath) { this.jsonPath = jsonPath; }
    public List<DatasetDefinition> getDatasets() { return datasets; }
    public void setDatasets(List<DatasetDefinition> datasets) { this.datasets = datasets; }

    @Override
    public DatasourceType getType() { return DatasourceType.api; }
}
