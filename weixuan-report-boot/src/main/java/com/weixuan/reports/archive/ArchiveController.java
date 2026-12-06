package com.weixuan.reports.archive;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 内置档案报表数据接口。
 *
 * <p>返回可直接渲染的 JSON 数组，内置模板本身也通过 API 数据集调用这些接口。
 * 查询条件走 GET 查询串，由 {@code @RequestParam Map} 收集后交给
 * {@link ArchiveDataProvider}，外部实现按 Map 中的键自行封装查询条件。
 * 数据来源由当前容器中的 {@link ArchiveDataProvider} 决定。</p>
 *
 * @author weixuan
 */
@RestController
@RequestMapping("${weixuan.api-prefix:/api/weixuan}/archive")
public class ArchiveController {

    private final ArchiveReportDataBean dataBean;

    public ArchiveController(ArchiveReportDataBean dataBean) {
        this.dataBean = dataBean;
    }

    @GetMapping("/fileCatalog")
    public List<Map<String, Object>> fileCatalog(@RequestParam Map<String, String> params) {
        return load(ArchiveReportType.FILE_CATALOG, params);
    }

    @GetMapping("/volumeCatalog")
    public List<Map<String, Object>> volumeCatalog(@RequestParam Map<String, String> params) {
        return load(ArchiveReportType.VOLUME_CATALOG, params);
    }

    @GetMapping("/boxCatalog")
    public List<Map<String, Object>> boxCatalog(@RequestParam Map<String, String> params) {
        return load(ArchiveReportType.BOX_CATALOG, params);
    }

    @GetMapping("/backupNote")
    public List<Map<String, Object>> backupNote(@RequestParam Map<String, String> params) {
        return load(ArchiveReportType.BACKUP_NOTE, params);
    }

    @GetMapping("/spineLabel")
    public List<Map<String, Object>> spineLabel(@RequestParam Map<String, String> params) {
        return load(ArchiveReportType.SPINE_LABEL, params);
    }

    @GetMapping("/coverLabel")
    public List<Map<String, Object>> coverLabel(@RequestParam Map<String, String> params) {
        return load(ArchiveReportType.COVER_LABEL, params);
    }

    private List<Map<String, Object>> load(ArchiveReportType type, Map<String, String> params) {
        return dataBean.loadDataset(null, type.getCode(), new LinkedHashMap<String, Object>(params));
    }
}
