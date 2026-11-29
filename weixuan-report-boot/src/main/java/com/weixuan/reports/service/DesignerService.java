package com.weixuan.reports.service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.antlr.v4.runtime.ANTLRInputStream;
import org.antlr.v4.runtime.CommonTokenStream;
import org.apache.commons.io.IOUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.weixuan.reports.service.dto.ReportDefView;
import com.weixuan.reports.definition.ReportDefinition;
import com.weixuan.reports.dsl.ReportParserLexer;
import com.weixuan.reports.dsl.ReportParserParser;
import com.weixuan.reports.dsl.ReportParserParser.DatasetContext;
import com.weixuan.reports.export.ReportRender;
import com.weixuan.reports.expression.ErrorInfo;
import com.weixuan.reports.expression.ScriptErrorListener;
import com.weixuan.reports.parser.ReportParser;
import com.weixuan.reports.provider.report.ReportProvider;

/**
 * 设计器业务服务
 * 重写自 DesignerServletAction，零 Servlet 依赖。
 *
 * @author weixuan
 */
@Service
public class DesignerService {
    @Autowired
    private ReportRender reportRender;
    @Autowired
    private ReportParser reportParser;
    @Autowired
    private List<ReportProvider> reportProviders;
    @Autowired
    private PreviewCacheService previewCache;

    @Autowired(required = false)
    private EnterpriseStoreService enterpriseStore;

    /** 设计器实时预览的报表 key */
    public static final String PREVIEW_KEY = "p";

    /** 加载报表定义（设计器用） */
    public ReportDefView loadReport(String scope, String file) {
        if (file == null || file.trim().length() == 0) {
            throw new IllegalArgumentException("Report file can not be null.");
        }
        file = decodeFileName(file);
        Object obj = previewCache.get(scope, file);
        if (obj instanceof ReportDefinition) {
            previewCache.remove(scope, file);
            return new ReportDefView((ReportDefinition) obj);
        }
        return new ReportDefView(reportRender.parseReport(file));
    }

    /** 保存报表 XML（兼容旧调用，操作人默认 system） */
    public void saveReportFile(String file, String content) { saveReportFile(file, content, "system", null); }

    public void saveReportFile(String file, String content, String operator) { saveReportFile(file, content, operator, null); }

    /** 保存报表 XML：存文件 + 重建缓存 */
    public void saveReportFile(String file, String content, String operator, String reportType) {
        if (file == null) throw new IllegalArgumentException("Report file can not be null.");
        file = decodeFileName(file);
        content = decodeContent(content);
        ReportProvider provider = findProvider(file);
        boolean changed = true;
        if (enterpriseStore != null && file.startsWith("db:")) {
            String old = ((com.weixuan.reports.provider.DatabaseReportProvider) provider).loadContent(file);
            changed = old == null || !old.equals(content);
        }
        if (reportType != null && provider instanceof com.weixuan.reports.provider.DatabaseReportProvider) {
            ((com.weixuan.reports.provider.DatabaseReportProvider) provider).saveReport(file, content, reportType);
        } else {
            provider.saveReport(file, content);
        }
        if (enterpriseStore != null && file.startsWith("db:") && changed) {
            enterpriseStore.snapshotVersion(file.substring(3), content, "保存报表", operator);
            enterpriseStore.log("report", file, "save", "保存报表内容", operator);
        }
        InputStream in = null;
        try {
            in = new ByteArrayInputStream(content.getBytes("utf-8"));
            ReportDefinition def = reportParser.parse(in, file);
            reportRender.rebuildReportDefinition(def);
            com.weixuan.reports.cache.CacheUtils.cacheReportDefinition(file, def);
        } catch (Exception e) {
            throw new RuntimeException("Save report failed: " + e.getMessage(), e);
        } finally {
            IOUtils.closeQuietly(in);
        }
    }

    /** 删除报表 */
    public void deleteReportFile(String file) { deleteReportFile(file, "system"); }

    public void deleteReportFile(String file, String operator) {
        if (file == null) throw new IllegalArgumentException("Report file can not be null.");
        file = decodeFileName(file);
        findProvider(file).deleteReport(file);
        if (enterpriseStore != null && file.startsWith("db:")) {
            String name = file.substring(3);
            enterpriseStore.deleteVersions(name);
            enterpriseStore.log("report", file, "delete", "删除报表", operator);
        }
    }

    /** 保存设计器预览数据到缓存 */
    public void savePreviewData(String scope, String content) {
        if (content == null) throw new IllegalArgumentException("Content can not be null.");
        content = decodeContent(content);
        InputStream in = null;
        try {
            in = new ByteArrayInputStream(content.getBytes("utf-8"));
            ReportDefinition def = reportParser.parse(in, PREVIEW_KEY);
            reportRender.rebuildReportDefinition(def);
            previewCache.put(scope, PREVIEW_KEY, def);
        } catch (Exception e) {
            throw new RuntimeException("Save preview data failed: " + e.getMessage(), e);
        } finally {
            IOUtils.closeQuietly(in);
        }
    }

    /** 取预览中的报表定义 */
    public ReportDefinition getPreviewDefinition(String scope) {
        Object obj = previewCache.get(scope, PREVIEW_KEY);
        if (!(obj instanceof ReportDefinition)) {
            throw new IllegalStateException("Preview data expired, can not do preview.");
        }
        return (ReportDefinition) obj;
    }

    /** 报表提供者列表 */
    public List<ReportProvider> loadReportProviders() {
        List<ReportProvider> list = new ArrayList<ReportProvider>();
        for (ReportProvider p : reportProviders) {
            if (!p.disabled() && p.getName() != null) list.add(p);
        }
        return list;
    }

    /** 表达式语法校验 */
    public List<ErrorInfo> scriptValidation(String content) {
        return validate(content, false);
    }

    /** 条件表达式语法校验 */
    public List<ErrorInfo> conditionScriptValidation(String content) {
        return validate(content, true);
    }

    private List<ErrorInfo> validate(String content, boolean condition) {
        if (content == null) content = "";
        ANTLRInputStream input = new ANTLRInputStream(content);
        ReportParserLexer lexer = new ReportParserLexer(input);
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        ReportParserParser parser = new ReportParserParser(tokens);
        ScriptErrorListener listener = new ScriptErrorListener();
        parser.removeErrorListeners();
        parser.addErrorListener(listener);
        if (condition) parser.expr(); else parser.expression();
        return listener.getInfos();
    }

    /** 解析表达式中的数据集名 */
    public Map<String, String> parseDatasetName(String expr) {
        ANTLRInputStream input = new ANTLRInputStream(expr == null ? "" : expr);
        ReportParserLexer lexer = new ReportParserLexer(input);
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        ReportParserParser parser = new ReportParserParser(tokens);
        parser.removeErrorListeners();
        DatasetContext ctx = parser.dataset();
        Map<String, String> result = new HashMap<String, String>();
        result.put("datasetName", ctx.Identifier().getText());
        return result;
    }

    private ReportProvider findProvider(String file) {
        for (ReportProvider provider : reportProviders) {
            if (file.startsWith(provider.getPrefix())) return provider;
        }
        throw new IllegalArgumentException("File [" + file + "] not found available report provider.");
    }

    /** 文件名两次 URL 解码（对齐 ReportUtils.decodeFileName） */
    private String decodeFileName(String file) {
        try {
            return URLDecoder.decode(URLDecoder.decode(file, "UTF-8"), "UTF-8");
        } catch (Exception e) {
            return file;
        }
    }

    /** 内容一次 URL 解码（对齐 BaseServletAction.decodeContent） */
    private String decodeContent(String content) {
        try {
            return URLDecoder.decode(content, "UTF-8");
        } catch (Exception e) {
            return content;
        }
    }
}
