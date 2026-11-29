package com.weixuan.reports.web;

import java.util.Map;

import javax.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.weixuan.reports.service.PreviewService;
import com.weixuan.reports.service.dto.ReportQuery;
import com.weixuan.reports.definition.Paper;
import com.weixuan.reports.export.html.HtmlReport;

/**
 * 报表预览 REST 接口
 *
 * @author weixuan
 */
@RestController
@RequestMapping("${weixuan.api-prefix:/api/weixuan}/preview")
public class PreviewController {
    @Autowired
    private PreviewService previewService;

    /** 加载报表预览数据（HTML + 样式 + 图表数据） */
    @GetMapping("/loadData")
    public HtmlReport loadData(HttpServletRequest req) {
        ReportQuery q = RequestSupport.query(req);
        return previewService.loadData(
                RequestSupport.scope(req),
                q.getFile(),
                req.getContextPath(),
                q.getPageIndex(),
                RequestSupport.parameters(req, q));
    }

    /** 打印用 HTML */
    @PostMapping("/loadPrintPages")
    public Map<String, Object> loadPrintPages(HttpServletRequest req) {
        ReportQuery q = RequestSupport.query(req);
        return previewService.loadPrintPages(
                RequestSupport.scope(req), q.getFile(), RequestSupport.parameters(req, q));
    }

    /** 纸张设置 */
    @GetMapping("/loadPagePaper")
    public Paper loadPagePaper(HttpServletRequest req) {
        ReportQuery q = RequestSupport.query(req);
        return previewService.loadPagePaper(RequestSupport.scope(req), q.getFile());
    }
}
