package com.weixuan.reports.service;

import java.io.ByteArrayOutputStream;
import java.net.URLDecoder;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.weixuan.reports.build.ReportBuilder;
import com.weixuan.reports.definition.Paper;
import com.weixuan.reports.definition.ReportDefinition;
import com.weixuan.reports.export.ExportConfigureImpl;
import com.weixuan.reports.export.ExportManager;
import com.weixuan.reports.export.ReportRender;
import com.weixuan.reports.export.excel.high.ExcelProducer;
import com.weixuan.reports.export.excel.low.Excel97Producer;
import com.weixuan.reports.export.pdf.PdfProducer;
import com.weixuan.reports.export.word.high.WordProducer;
import com.weixuan.reports.model.Report;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 报表导出服务
 * 重写自 ExportPdf/Word/Excel/Excel97 ServletAction。
 * 返回 byte[] 而非直接写 HttpServletResponse，由 Controller 设置响应头。
 *
 * @author weixuan
 */
@Service
public class ExportService {
    @Autowired
    private ReportBuilder reportBuilder;
    @Autowired
    private ExportManager exportManager;
    @Autowired
    private ReportRender reportRender;
    @Autowired
    private PreviewCacheService previewCache;

    private final PdfProducer pdfProducer = new PdfProducer();
    private final WordProducer wordProducer = new WordProducer();
    private final ExcelProducer excelProducer = new ExcelProducer();
    private final Excel97Producer excel97Producer = new Excel97Producer();
    private final ObjectMapper mapper = new ObjectMapper();

    public enum Format { PDF, WORD, EXCEL, EXCEL97 }

    /** 导出报表，返回字节数组 */
    public byte[] export(String scope, String file, Map<String, Object> parameters,
                         Format format, boolean withPaging, boolean withSheet) {
        if (file == null) throw new IllegalArgumentException("Report file can not be null.");
        file = decode(file);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            if (DesignerService.PREVIEW_KEY.equals(file)) {
                // 设计器预览分支：直接 Producer 输出
                Object cached = previewCache.get(scope, DesignerService.PREVIEW_KEY);
                if (!(cached instanceof ReportDefinition)) {
                    throw new IllegalStateException("Preview data expired, can not do preview.");
                }
                Report report = reportBuilder.buildReport((ReportDefinition) cached, parameters);
                switch (format) {
                    case PDF: pdfProducer.produce(report, out); break;
                    case WORD: wordProducer.produce(report, out); break;
                    case EXCEL:
                        if (withPaging) excelProducer.produceWithPaging(report, out);
                        else if (withSheet) excelProducer.produceWithSheet(report, out);
                        else excelProducer.produce(report, out);
                        break;
                    case EXCEL97:
                        if (withPaging) excel97Producer.produceWithPaging(report, out);
                        else if (withSheet) excel97Producer.produceWithSheet(report, out);
                        else excel97Producer.produce(report, out);
                        break;
                }
            } else {
                // 常规分支：走 ExportManager
                ExportConfigureImpl config = new ExportConfigureImpl(file, parameters, out);
                switch (format) {
                    case PDF: exportManager.exportPdf(config); break;
                    case WORD: exportManager.exportWord(config); break;
                    case EXCEL:
                        if (withPaging) exportManager.exportExcelWithPaging(config);
                        else if (withSheet) exportManager.exportExcelWithPagingSheet(config);
                        else exportManager.exportExcel(config);
                        break;
                    case EXCEL97:
                        // 修正原 console 的不一致：真正调用 97 版导出
                        if (withPaging) exportManager.exportExcel97WithPaging(config);
                        else if (withSheet) exportManager.exportExcel97WithPagingSheet(config);
                        else exportManager.exportExcel97(config);
                        break;
                }
            }
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Export " + format + " failed: " + e.getMessage(), e);
        }
    }

    /** PDF 重新分页（newPaging），无返回值，仅更新内存中的报表 */
    public void repaging(String scope, String file, String paperJson) {
        if (paperJson == null || paperJson.trim().length() == 0) return;
        try {
            Paper paper = mapper.readValue(paperJson, Paper.class);
            if (file == null) return;
            file = decode(file);
            ReportDefinition def = DesignerService.PREVIEW_KEY.equals(file)
                ? (ReportDefinition) previewCache.get(scope, DesignerService.PREVIEW_KEY)
                : reportRender.getReportDefinition(file);
            Report report = reportBuilder.buildReport(def, new java.util.HashMap<String, Object>());
            report.rePaging(paper);
        } catch (Exception e) {
            throw new RuntimeException("Repaging failed: " + e.getMessage(), e);
        }
    }

    private String decode(String text) {
        if (text == null) return null;
        try { return URLDecoder.decode(text, "UTF-8"); }
        catch (Exception e) { return text; }
    }
}
