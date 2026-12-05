package com.weixuan.reports.web;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.weixuan.reports.service.DbSchema;
import com.weixuan.reports.service.EnterpriseStoreService;

/**
 * 企业级管理接口：版本历史、操作日志、用户、角色、分类、标签、表结构信息。
 */
@RestController
@RequestMapping("${weixuan.api-prefix:/api/weixuan}/admin")
public class EnterpriseController {

    @Autowired
    private EnterpriseStoreService store;

    @Autowired
    private DbSchema schema;

    // ============ 表结构/方言 ============
    @GetMapping("/schema")
    public Map<String, Object> schema() {
        Map<String, Object> m = new java.util.LinkedHashMap<String, Object>();
        m.put("dialect", schema.getDialect());
        m.put("tables", schema.listTables());
        return m;
    }

    // ============ 报表版本 ============
    @GetMapping("/versions")
    public List<Map<String, Object>> versions(@RequestParam String report) {
        return store.listVersions(report);
    }

    @PostMapping("/version/content")
    public String versionContent(@RequestParam String report, @RequestParam int version) {
        return store.getVersionContent(report, version);
    }

    @PostMapping("/rollback")
    public Map<String, Object> rollback(@RequestParam String report, @RequestParam int version) {
        boolean ok = store.rollback(report, version, "system");
        Map<String, Object> m = new java.util.LinkedHashMap<String, Object>();
        m.put("success", ok);
        return m;
    }

    // ============ 操作日志 ============
    @GetMapping("/logs")
    public List<Map<String, Object>> logs(
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String entityId,
            @RequestParam(defaultValue = "100") int limit) {
        return store.listLogs(entityType, entityId, limit);
    }

    // ============ 报表-数据集关联 ============
    @GetMapping("/reportDatasets")
    public List<Map<String, Object>> reportDatasets(@RequestParam String report) {
        return store.listReportDatasets(report);
    }
    @PostMapping("/bindDataset")
    public Map<String, Object> bindDataset(@RequestParam String report, @RequestParam String datasetId,
                                           @RequestParam(defaultValue = "global") String scope) {
        store.bindDataset(report, datasetId, scope);
        return ok();
    }
    @PostMapping("/unbindDataset")
    public Map<String, Object> unbindDataset(@RequestParam String report, @RequestParam String datasetId) {
        store.unbindDataset(report, datasetId);
        return ok();
    }

    // ============ 用户 ============
    @GetMapping("/users")
    public List<Map<String, Object>> users() { return store.listUsers(); }
    @PostMapping("/user/save")
    public Map<String, Object> saveUser(@RequestBody Map<String, Object> body) { return store.saveUser(body); }
    @PostMapping("/user/delete")
    public Map<String, Object> deleteUser(@RequestParam String id) { store.deleteUser(id); return ok(); }
    @PostMapping("/user/role")
    public Map<String, Object> assignRole(@RequestParam String userId, @RequestParam String roleId) {
        store.assignRole(userId, roleId); return ok();
    }
    @GetMapping("/user/roles")
    public List<String> rolesOfUser(@RequestParam String userId) { return store.rolesOfUser(userId); }

    // ============ 角色 ============
    @GetMapping("/roles")
    public List<Map<String, Object>> roles() { return store.listRoles(); }
    @PostMapping("/role/save")
    public Map<String, Object> saveRole(@RequestBody Map<String, Object> body) { return store.saveRole(body); }
    @PostMapping("/role/delete")
    public Map<String, Object> deleteRole(@RequestParam String id) { store.deleteRole(id); return ok(); }

    // ============ 分类 ============
    @GetMapping("/categories")
    public List<Map<String, Object>> categories() { return store.listCategories(); }
    @PostMapping("/category/save")
    public Map<String, Object> saveCategory(@RequestBody Map<String, Object> body) { return store.saveCategory(body); }
    @PostMapping("/category/delete")
    public Map<String, Object> deleteCategory(@RequestParam String id) { store.deleteCategory(id); return ok(); }

    /** 给报表设置分类（report 兼容 db: 前缀；categoryId 为空表示取消分类） */
    @PostMapping("/report/category")
    public Map<String, Object> setReportCategory(@RequestParam String report,
                                                 @RequestParam(required = false) String categoryId) {
        store.setReportCategory(report, categoryId);
        return ok();
    }

    // ============ 标签 ============
    @GetMapping("/tags")
    public List<String> tags(@RequestParam String report) { return store.tagsOf(report); }
    @PostMapping("/tag/add")
    public Map<String, Object> addTag(@RequestParam String report, @RequestParam String tag) {
        store.addTag(report, tag); return ok();
    }
    @PostMapping("/tag/remove")
    public Map<String, Object> removeTag(@RequestParam String report, @RequestParam String tag) {
        store.removeTag(report, tag); return ok();
    }

    private Map<String, Object> ok() {
        Map<String, Object> m = new java.util.LinkedHashMap<String, Object>();
        m.put("success", true);
        return m;
    }
}
