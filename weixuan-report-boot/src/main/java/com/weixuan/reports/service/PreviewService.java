package com.weixuan.reports.service;

import java.net.URLDecoder;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.weixuan.reports.build.Context;
import com.weixuan.reports.build.ReportBuilder;
import com.weixuan.reports.cache.CacheUtils;
import com.weixuan.reports.definition.Paper;
import com.weixuan.reports.definition.ReportDefinition;
import com.weixuan.reports.build.paging.Page;
import com.weixuan.reports.export.ExportManager;
import com.weixuan.reports.export.FullPageData;
import com.weixuan.reports.export.PageBuilder;
import com.weixuan.reports.export.ReportRender;
import com.weixuan.reports.export.SinglePageData;
import com.weixuan.reports.export.html.HtmlProducer;
import com.weixuan.reports.export.html.HtmlReport;
import com.weixuan.reports.model.Report;

/**
 * 报表预览服务
 * 重写自 HtmlPreviewServletAction，零 Servlet 依赖。
 *
 * @author weixuan
 */
@Service
public class PreviewService {
    @Autowired
    private ExportManager exportManager;
    @Autowired
    private ReportBuilder reportBuilder;
    @Autowired
    private ReportRender reportRender;
    @Autowired
    private PreviewCacheService previewCache;

    private final HtmlProducer htmlProducer = new HtmlProducer();

    /**
     * 加载报表预览数据（替代 loadData）
     * @param file 报表文件（"p" 表示设计器预览）
     * @param contextPath 应用上下文路径（原从 req 取，现由 Controller 传入）
     * @param pageIndex 页码
     * @param parameters 报表业务参数
     */
    public HtmlReport loadData(String scope, String file, String contextPath, String pageIndex,
                               Map<String, Object> parameters) {
        if (file == null || file.trim().length() == 0) {
            throw new IllegalArgumentException("Report file can not be null.");
        }
        file = decode(file);

        if (DesignerService.PREVIEW_KEY.equals(file)) {
            // ===== 设计器实时预览分支 =====
            ReportDefinition def = previewCache.get(scope, DesignerService.PREVIEW_KEY) instanceof ReportDefinition
                ? (ReportDefinition) previewCache.get(scope, DesignerService.PREVIEW_KEY) : null;
            if (def == null) {
                throw new IllegalStateException("Preview data expired, can not do preview.");
            }
            Report report = reportBuilder.buildReport(def, parameters);
            cacheChartData(report);

            HtmlReport htmlReport = new HtmlReport();
            if (pageIndex != null && pageIndex.trim().length() > 0 && !"0".equals(pageIndex)) {
                Context context = report.getContext();
                int index = Integer.parseInt(pageIndex);
                SinglePageData pageData = PageBuilder.buildSinglePageData(index, report);
                List<Page> pages = pageData.getPages();
                String html;
                if (pages.size() == 1) {
                    html = htmlProducer.produce(context, pages.get(0), false);
                } else {
                    html = htmlProducer.produce(context, pages, pageData.getColumnMargin(), false);
                }
                htmlReport.setTotalPage(pageData.getTotalPages());
                htmlReport.setPageIndex(index);
                if (report.getPaper() != null && report.getPaper().isColumnEnabled()) {
                    htmlReport.setColumn(report.getPaper().getColumnCount());
                }
                htmlReport.setContent(html);
            } else {
                htmlReport.setContent(htmlProducer.produce(report));
            }
            htmlReport.setChartDatas(report.getContext().getChartDataMap().values());
            htmlReport.setTotalPage(report.getPages().size());
            htmlReport.setStyle(def.getStyle());
            htmlReport.setSearchFormData(def.buildSearchFormData(report.getContext().getDatasetMap(), parameters));
            htmlReport.setReportAlign(report.getPaper().getHtmlReportAlign().name());
            htmlReport.setHtmlIntervalRefreshValue(report.getPaper().getHtmlIntervalRefreshValue());
            return htmlReport;
        } else {
            // ===== 常规报表分支 =====
            if (pageIndex != null && pageIndex.trim().length() > 0 && !"0".equals(pageIndex)) {
                return exportManager.exportHtml(file, contextPath, parameters, Integer.parseInt(pageIndex));
            }
            return exportManager.exportHtml(file, contextPath, parameters);
        }
    }

    /** 打印用 HTML（替代 loadPrintPages） */
    public Map<String, Object> loadPrintPages(String scope, String file, Map<String, Object> parameters) {
        if (file == null) throw new IllegalArgumentException("Report file can not be null.");
        file = decode(file);
        ReportDefinition def = DesignerService.PREVIEW_KEY.equals(file)
            ? (ReportDefinition) previewCache.get(scope, DesignerService.PREVIEW_KEY)
            : reportRender.getReportDefinition(file);
        Report report = reportBuilder.buildReport(def, parameters);
        cacheChartData(report);
        Context context = report.getContext();
        StringBuilder sb = new StringBuilder();
        FullPageData pageData = PageBuilder.buildFullPageData(report);
        List<List<Page>> pageList = pageData.getPageList();
        if (pageList != null && !pageList.isEmpty()) {
            for (List<Page> columnPages : pageList) {
                sb.append(htmlProducer.produce(context, columnPages, pageData.getColumnMargin(), false));
            }
        } else {
            for (int i = 0; i < report.getPages().size(); i++) {
                Page page = report.getPages().get(i);
                sb.append(htmlProducer.produce(context, page, i == 0));
            }
        }
        Map<String, Object> result = new java.util.HashMap<String, Object>();
        result.put("html", sb.toString());
        return result;
    }

    /** 取纸张设置（替代 loadPagePaper） */
    public Paper loadPagePaper(String scope, String file) {
        if (file == null) throw new IllegalArgumentException("Report file can not be null.");
        file = decode(file);
        ReportDefinition def = DesignerService.PREVIEW_KEY.equals(file)
            ? (ReportDefinition) previewCache.get(scope, DesignerService.PREVIEW_KEY)
            : reportRender.getReportDefinition(file);
        return def.getPaper();
    }

    private void cacheChartData(Report report) {
        Map<String, ?> chartMap = report.getContext().getChartDataMap();
        if (chartMap != null && !chartMap.isEmpty()) {
            CacheUtils.storeChartDataMap((Map) chartMap);
        }
    }

    private String decode(String text) {
        if (text == null) return null;
        try { return URLDecoder.decode(text, "UTF-8"); }
        catch (Exception e) { return text; }
    }
}
