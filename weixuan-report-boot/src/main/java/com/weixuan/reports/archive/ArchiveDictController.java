package com.weixuan.reports.archive;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 档案字典配置：密级、保密期限、保管期限。
 *
 * @author weixuan
 */
@RestController
@RequestMapping("${weixuan.api-prefix:/api/weixuan}/meta/dict")
public class ArchiveDictController {

    private final ArchiveDictionaryService dictionaryService;

    public ArchiveDictController(ArchiveDictionaryService dictionaryService) {
        this.dictionaryService = dictionaryService;
    }

    @GetMapping
    public Map<String, Object> list() {
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("external", dictionaryService.hasExternalProvider());
        body.put("items", dictionaryService.listForEdit());
        return body;
    }

    @PostMapping("/delete")
    public Object delete(@RequestBody Map<String, Object> item) {
        try {
            dictionaryService.delete(item == null ? null : String.valueOf(item.get("id")));
            return list();
        } catch (RuntimeException e) {
            return error(e);
        }
    }

    @PostMapping("/save")
    public Object save(@RequestBody Map<String, Object> item) {
        try {
            return dictionaryService.save(item);
        } catch (RuntimeException e) {
            return error(e);
        }
    }

    @PostMapping("/browse")
    public Object browse(@RequestBody Map<String, Object> item) {
        try {
            return dictionaryService.browse(item);
        } catch (RuntimeException e) {
            return error(e);
        }
    }

    @PostMapping("/types")
    public Object types(@RequestBody Map<String, Object> item) {
        try {
            List<Map<String, String>> rows = dictionaryService.listTypes(item);
            Map<String, Object> body = new LinkedHashMap<String, Object>();
            body.put("items", rows);
            body.put("total", rows.size());
            return body;
        } catch (RuntimeException e) {
            return error(e);
        }
    }

    @PostMapping("/test")
    @SuppressWarnings("unchecked")
    public Object test(@RequestBody Map<String, Object> item) {
        try {
            Object raw = item.get("parameters");
            Map<String, Object> parameters = raw instanceof Map
                    ? (Map<String, Object>) raw
                    : new LinkedHashMap<String, Object>();
            List<Map<String, String>> rows = dictionaryService.preview(item, parameters);
            Map<String, Object> body = new LinkedHashMap<String, Object>();
            body.put("items", rows);
            body.put("total", rows.size());
            return body;
        } catch (RuntimeException e) {
            return error(e);
        }
    }

    private Map<String, Object> error(Exception e) {
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("error", e.getMessage() == null ? e.toString() : e.getMessage());
        return body;
    }
}
