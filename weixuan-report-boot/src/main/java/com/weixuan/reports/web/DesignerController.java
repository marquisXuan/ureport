package com.weixuan.reports.web;

import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.weixuan.reports.service.DesignerService;
import com.weixuan.reports.service.dto.ReportDefView;
import com.weixuan.reports.expression.ErrorInfo;
import com.weixuan.reports.provider.report.ReportProvider;

/**
 * 设计器 REST 接口
 * 只做参数绑定与响应封装，业务逻辑全部在 DesignerService。
 *
 * @author weixuan
 */
@RestController
@RequestMapping("${weixuan.api-prefix:/api/weixuan}/designer")
public class DesignerController {
    @Autowired
    private DesignerService designerService;

    @PostMapping("/loadReport")
    public ReportDefView loadReport(HttpServletRequest req, @RequestParam("file") String file) {
        return designerService.loadReport(RequestSupport.scope(req), file);
    }

    @PostMapping("/saveReportFile")
    public void saveReportFile(HttpServletRequest req, @RequestParam("file") String file,
                               @RequestParam("content") String content,
                               @RequestParam(value = "reportType", required = false) String reportType) {
        designerService.saveReportFile(file, content, RequestSupport.operator(req), reportType);
    }

    @PostMapping("/deleteReportFile")
    public void deleteReportFile(HttpServletRequest req, @RequestParam("file") String file) {
        designerService.deleteReportFile(file, RequestSupport.operator(req));
    }

    @PostMapping("/savePreviewData")
    public void savePreviewData(HttpServletRequest req, @RequestParam("content") String content) {
        designerService.savePreviewData(RequestSupport.scope(req), content);
    }

    @GetMapping("/loadReportProviders")
    public List<ReportProvider> loadReportProviders() {
        return designerService.loadReportProviders();
    }

    @PostMapping("/scriptValidation")
    public List<ErrorInfo> scriptValidation(@RequestParam("content") String content) {
        return designerService.scriptValidation(content);
    }

    @PostMapping("/conditionScriptValidation")
    public List<ErrorInfo> conditionScriptValidation(@RequestParam("content") String content) {
        return designerService.conditionScriptValidation(content);
    }

    @PostMapping("/parseDatasetName")
    public Map<String, String> parseDatasetName(@RequestParam("expr") String expr) {
        return designerService.parseDatasetName(expr);
    }
}
