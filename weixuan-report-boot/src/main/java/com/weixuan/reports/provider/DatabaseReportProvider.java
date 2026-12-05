package com.weixuan.reports.provider;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.weixuan.reports.provider.report.ReportFile;
import com.weixuan.reports.provider.report.ReportProvider;
import com.weixuan.reports.service.DbStoreService;

/**
 * 数据库报表提供者（前缀 db:）。
 * 报表存数据库，不再依赖文件路径，重启/集成到其他项目都不丢。
 * weixuan.storage.type=file 时自动禁用，回退到文件模式。
 *
 * @author weixuan
 */
@Component
public class DatabaseReportProvider implements ReportProvider {

    private static final String PREFIX = "db:";

    @Autowired
    private DbStoreService store;

    @Value("${weixuan.storage.type:db}")
    private String storageType;

    private boolean enabled() { return !"file".equalsIgnoreCase(storageType); }

    public InputStream loadReport(String file) {
        String content = loadContent(file);
        if (content == null) return null;
        return new ByteArrayInputStream(content.getBytes(java.nio.charset.Charset.forName("utf-8")));
    }

    /** 直接取报表 XML 字符串（供版本对比使用） */
    public String loadContent(String file) { return store.loadReport(strip(file)); }

    public void deleteReport(String file) { store.deleteReport(strip(file)); }

    public void saveReport(String file, String content) { store.saveReport(strip(file), content); }

    /** 保存时指定报表类型（内置 / 预置 / 自定义） */
    public void saveReport(String file, String content, String reportType) { store.saveReport(strip(file), content, reportType); }

    public List<ReportFile> getReportFiles() {
        List<ReportFile> list = new ArrayList<ReportFile>();
        if (!enabled()) return list;
        for (Map<String, Object> row : store.listReportFiles()) {
            String name = String.valueOf(row.get("name"));
            Calendar cal = Calendar.getInstance();
            ReportFile rf = new ReportFile(name, cal.getTime());
            rf.setReportType(row.get("reportType") == null ? "custom" : String.valueOf(row.get("reportType")));
            rf.setCategoryId(row.get("categoryId") == null ? null : String.valueOf(row.get("categoryId")));
            rf.setCategoryName(row.get("categoryName") == null ? null : String.valueOf(row.get("categoryName")));
            list.add(rf);
        }
        return list;
    }

    public String getName() { return "数据库"; }
    public boolean disabled() { return !enabled(); }
    public String getPrefix() { return PREFIX; }

    private String strip(String file) {
        return file.startsWith(PREFIX) ? file.substring(PREFIX.length()) : file;
    }
}
