package com.weixuan.reports.definition.datasource;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.weixuan.reports.definition.dataset.DatasetDefinition;
import com.weixuan.reports.definition.dataset.Field;

/**
 * API 数据集定义：每个数据集对应一个 HTTP 接口，返回 JSON 数组。
 * URL 支持 ${参数名} 占位符，参数来自报表 URL 查询串。
 *
 * @author weixuan
 */
public class ApiDatasetDefinition implements DatasetDefinition, Serializable {
    private static final long serialVersionUID = 1L;

    private String name;
    private String url;                       // 可覆盖数据源级别的 url
    private String method = "GET";
    private String contentType = "application/json";
    private String body;                      // POST 请求体（支持 ${参数}）
    private Map<String, String> headers = new HashMap<String, String>();
    private String jsonPath;                  // 可选：结果数组在 JSON 中的路径，如 data.list
    private List<Field> fields = new ArrayList<Field>();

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
    public List<Field> getFields() { return fields; }
    public void setFields(List<Field> fields) { this.fields = fields; }
}
