package com.weixuan.reports.web;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.weixuan.reports.service.DatasourceService;
import com.weixuan.reports.service.DriverService;
import com.weixuan.reports.service.MetaStoreService;
import com.weixuan.reports.service.dto.ConnectionParam;
import com.weixuan.reports.service.dto.DataResult;
import com.weixuan.reports.utils.ApiClient;

/**
 * 元数据管理 REST 接口：数据源 / 数据集。
 * 定义存 MetaStoreService，连接探测与取数复用 DatasourceService。
 *
 * @author weixuan
 */
@RestController
@RequestMapping("${weixuan.api-prefix:/api/weixuan}/meta")
public class MetaController {
    @Autowired
    private MetaStoreService metaStore;
    @Autowired
    private DatasourceService datasourceService;
    @Autowired
    private DriverService driverService;

    // ==================== 数据源 ====================
    @GetMapping("/datasources")
    public List<Map<String, Object>> listDatasources() {
        return metaStore.listDatasources();
    }

    @PostMapping("/datasource/save")
    public Map<String, Object> saveDatasource(@RequestBody Map<String, Object> item) {
        return metaStore.saveDatasource(item);
    }

    @PostMapping("/datasource/delete")
    public void deleteDatasource(@RequestParam("id") String id) {
        metaStore.deleteDatasource(id);
    }

    // ==================== 数据集 ====================
    @GetMapping("/datasets")
    public List<Map<String, Object>> listDatasets() {
        return metaStore.listDatasets();
    }

    @PostMapping("/dataset/save")
    public Map<String, Object> saveDataset(@RequestBody Map<String, Object> item) {
        return metaStore.saveDataset(item);
    }

    @PostMapping("/dataset/delete")
    public void deleteDataset(@RequestParam("id") String id) {
        metaStore.deleteDataset(id);
    }

    /** 用数据集的 SQL 解析字段（需指定其数据源连接参数） */
    @PostMapping("/dataset/fields")
    public Object datasetFields(@RequestBody Map<String, Object> body) {
        try {
            ConnectionParam param = buildParam(body);
            return datasourceService.buildFields(param);
        } catch (Exception e) {
            return error(e);
        }
    }

    /** 预览数据集数据 */
    @PostMapping("/dataset/preview")
    public Object datasetPreview(@RequestBody Map<String, Object> body) {
        try {
            ConnectionParam param = buildParam(body);
            return datasourceService.previewData(param);
        } catch (Exception e) {
            return error(e);
        }
    }

    /** 测试数据集所属数据源的连接 */
    @PostMapping("/datasource/test")
    public Object testDatasource(@RequestBody Map<String, Object> body) {
        try {
            return datasourceService.testConnection(buildParam(body));
        } catch (Exception e) {
            return error(e);
        }
    }

    /** 列出数据源下的数据库表 */
    @PostMapping("/datasource/tables")
    public Object datasourceTables(@RequestBody Map<String, Object> body) {
        try {
            return datasourceService.buildDatabaseTables(buildParam(body));
        } catch (Exception e) {
            return error(e);
        }
    }

    /** 内置数据源名称 */
    @GetMapping("/buildinNames")
    public List<String> buildinNames() {
        return datasourceService.loadBuildinDatasources();
    }

    // ==================== JDBC 驱动 / 数据库类型 ====================
    /** 旧接口：列出可用驱动类（内置 + 从驱动目录 jar 扫描） */
    @GetMapping("/drivers")
    public List<Map<String, String>> drivers() {
        return driverService.listDrivers();
    }

    /**
     * 数据库类型元数据：驱动类、默认端口、URL 模板、驱动是否就绪。
     * 前端据此按 IP / 端口 / 库名快捷生成 JDBC URL，并只在驱动确实缺失时提示放 jar。
     */
    @GetMapping("/dbTypes")
    public List<Map<String, Object>> dbTypes() {
        return driverService.listDbTypes();
    }

    /** 宿主项目主数据源信息（不含密码）：存在时前端提供「项目默认数据源」选项 */
    @GetMapping("/defaultDatasource")
    public Map<String, Object> defaultDatasource() {
        return datasourceService.defaultDatasourceInfo();
    }

    /** 驱动目录绝对路径 */
    @GetMapping("/driverDir")
    public Map<String, String> driverDir() {
        Map<String, String> m = new HashMap<String, String>();
        m.put("path", driverService.driverDir());
        return m;
    }

    // ==================== API 数据源 ====================
    /** 测试 API 接口（返回数据行数与样例字段） */
    @PostMapping("/api/test")
    public Object apiTest(@RequestBody Map<String, Object> body) {
        try {
            List<?> rows = apiRequest(body);
            Map<String, Object> result = new HashMap<String, Object>();
            result.put("result", true);
            result.put("rows", rows == null ? 0 : rows.size());
            result.put("sample", rows == null || rows.isEmpty() ? null : rows.get(0));
            return result;
        } catch (Exception e) {
            Map<String, Object> result = new HashMap<String, Object>();
            result.put("result", false);
            result.put("error", e.getMessage() == null ? e.toString() : e.getMessage());
            return result;
        }
    }

    /** 递归展开嵌套 Map 的字段为点号路径；List 取首个元素展开一层 */
    @SuppressWarnings("unchecked")
    private void collectFields(Object value, String prefix, List<String> out, int depth) {
        if (depth > 8) return;
        if (value instanceof Map) {
            for (Map.Entry<String, ?> e : ((Map<String, ?>) value).entrySet()) {
                String key = e.getKey();
                String path = (prefix == null || prefix.length() == 0) ? key : prefix + "." + key;
                Object child = e.getValue();
                if (child instanceof Map) {
                    collectFields(child, path, out, depth + 1);
                } else if (child instanceof List) {
                    List<?> list = (List<?>) child;
                    if (!list.isEmpty() && list.get(0) instanceof Map) {
                        collectFields(list.get(0), path, out, depth + 1);
                    } else {
                        out.add(path);
                    }
                } else {
                    out.add(path);
                }
            }
        }
    }

    /** 解析 API 返回字段（递归展开嵌套对象） */
    @PostMapping("/api/fields")
    public Object apiFields(@RequestBody Map<String, Object> body) {
        try {
            List<?> rows = apiRequest(body);
            List<String> fields = new ArrayList<String>();
            if (rows != null && !rows.isEmpty() && rows.get(0) instanceof Map) {
                collectFields(rows.get(0), "", fields, 0);
            }
            return fields;
        } catch (Exception e) {
            return error(e);
        }
    }

    /** 预览 API 数据 */
    @PostMapping("/api/preview")
    public Object apiPreview(@RequestBody Map<String, Object> body) {
        try {
            List<?> rows = apiRequest(body);
            List<String> fields = new ArrayList<String>();
            if (rows != null && !rows.isEmpty() && rows.get(0) instanceof Map) {
                collectFields(rows.get(0), "", fields, 0);
            }
            DataResult result = new DataResult();
            int total = rows == null ? 0 : rows.size();
            int show = Math.min(total, 500);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> sub = (List<Map<String, Object>>) (rows == null ? new ArrayList<Object>() : rows.subList(0, show));
            result.setData(sub);
            result.setFields(fields);
            result.setTotal(total);
            result.setCurrentTotal(show);
            return result;
        } catch (Exception e) {
            return error(e);
        }
    }

    /** 组装参数并发起 API 请求 */
    private List<?> apiRequest(Map<String, Object> body) throws Exception {
        String url = str(body.get("url"));
        String method = str(body.get("method"));
        String contentType = str(body.get("contentType"));
        String requestBody = str(body.get("body"));
        String jsonPath = str(body.get("jsonPath"));
        @SuppressWarnings("unchecked")
        Map<String, String> headers = (Map<String, String>) body.get("headers");
        @SuppressWarnings("unchecked")
        Map<String, Object> params = (Map<String, Object>) body.get("params");
        return ApiClient.request(url, method, contentType, requestBody, headers, jsonPath, params);
    }

    // ==================== 私有 ====================
    private ConnectionParam buildParam(Map<String, Object> body) {
        ConnectionParam p = new ConnectionParam();
        p.setType(str(body.get("type")));
        p.setDriver(str(body.get("driver")));
        p.setUrl(str(body.get("url")));
        p.setUsername(str(body.get("username")));
        p.setPassword(str(body.get("password")));
        p.setName(str(body.get("name")));
        p.setSql(str(body.get("sql")));
        p.setParameters(str(body.get("parameters")));
        Object custom = body.get("customDriver");
        p.setCustomDriver(custom instanceof Boolean ? (Boolean) custom : "true".equalsIgnoreCase(str(custom)));
        Object useDefault = body.get("useDefault");
        p.setUseDefault(useDefault instanceof Boolean ? (Boolean) useDefault
                : "true".equalsIgnoreCase(str(useDefault)));
        return p;
    }

    private String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private Map<String, Object> error(Exception e) {
        Map<String, Object> m = new HashMap<String, Object>();
        m.put("error", e.getMessage() == null ? e.toString() : e.getMessage());
        return m;
    }
}
