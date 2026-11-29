package com.weixuan.reports.web;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.weixuan.reports.service.DatasourceService;
import com.weixuan.reports.service.dto.ConnectionParam;
import com.weixuan.reports.service.dto.DataResult;
import com.weixuan.reports.definition.dataset.Field;

/**
 * 数据源 REST 接口
 *
 * @author weixuan
 */
@RestController
@RequestMapping("${weixuan.api-prefix:/api/weixuan}/datasource")
public class DatasourceController {
    @Autowired
    private DatasourceService datasourceService;

    @GetMapping("/loadBuildinDatasources")
    public List<String> loadBuildinDatasources() {
        return datasourceService.loadBuildinDatasources();
    }

    @GetMapping("/loadMethods")
    public List<String> loadMethods(@RequestParam("beanId") String beanId) {
        return datasourceService.loadMethods(beanId);
    }

    @GetMapping("/buildClass")
    public List<Field> buildClass(@RequestParam("clazz") String clazz) {
        return datasourceService.buildClass(clazz);
    }

    @PostMapping("/buildDatabaseTables")
    public List<Map<String, String>> buildDatabaseTables(@ModelAttribute ConnectionParam param) {
        return datasourceService.buildDatabaseTables(param);
    }

    @PostMapping("/buildFields")
    public List<Field> buildFields(@ModelAttribute ConnectionParam param) {
        return datasourceService.buildFields(param);
    }

    @PostMapping("/previewData")
    public DataResult previewData(@ModelAttribute ConnectionParam param) {
        return datasourceService.previewData(param);
    }

    @PostMapping("/testConnection")
    public Map<String, Object> testConnection(@ModelAttribute ConnectionParam param) {
        return datasourceService.testConnection(param);
    }
}
