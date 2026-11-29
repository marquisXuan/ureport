package com.weixuan.reports.web;

import java.io.UnsupportedEncodingException;
import java.util.Map;

import javax.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.weixuan.reports.service.ExportService;
import com.weixuan.reports.service.ExportService.Format;
import com.weixuan.reports.service.dto.ReportQuery;

/**
 * 报表导出 REST 接口
 * 统一返回字节数组 + 响应头，替代原各 ServletAction 直接写 OutputStream。
 *
 * @author weixuan
 */
@RestController
@RequestMapping("${weixuan.api-prefix:/api/weixuan}")
public class ExportController {
    @Autowired
    private ExportService exportService;

    // ============ PDF ============
    @GetMapping("/pdf")
    public ResponseEntity<byte[]> exportPdf(HttpServletRequest req) {
        return doExport(req, Format.PDF, false, false, false);
    }

    @GetMapping("/pdf/show")
    public ResponseEntity<byte[]> showPdf(HttpServletRequest req) {
        return doExport(req, Format.PDF, true, false, false);
    }

    @GetMapping("/pdf/newPaging")
    public ResponseEntity<String> pdfNewPaging(HttpServletRequest req) {
        ReportQuery q = RequestSupport.query(req);
        exportService.repaging(RequestSupport.scope(req), q.getFile(), q.getPaper());
        return ResponseEntity.ok("ok");
    }

    // ============ Word ============
    @GetMapping("/word")
    public ResponseEntity<byte[]> exportWord(HttpServletRequest req) {
        return doExport(req, Format.WORD, false, false, false);
    }

    // ============ Excel ============
    @GetMapping("/excel")
    public ResponseEntity<byte[]> exportExcel(HttpServletRequest req) {
        return doExport(req, Format.EXCEL, false, false, false);
    }

    @GetMapping("/excel/paging")
    public ResponseEntity<byte[]> exportExcelPaging(HttpServletRequest req) {
        return doExport(req, Format.EXCEL, false, true, false);
    }

    @GetMapping("/excel/sheet")
    public ResponseEntity<byte[]> exportExcelSheet(HttpServletRequest req) {
        return doExport(req, Format.EXCEL, false, false, true);
    }

    // ============ Excel97 ============
    @GetMapping("/excel97")
    public ResponseEntity<byte[]> exportExcel97(HttpServletRequest req) {
        return doExport(req, Format.EXCEL97, false, false, false);
    }

    @GetMapping("/excel97/paging")
    public ResponseEntity<byte[]> exportExcel97Paging(HttpServletRequest req) {
        return doExport(req, Format.EXCEL97, false, true, false);
    }

    @GetMapping("/excel97/sheet")
    public ResponseEntity<byte[]> exportExcel97Sheet(HttpServletRequest req) {
        return doExport(req, Format.EXCEL97, false, false, true);
    }

    /** 统一导出处理 */
    private ResponseEntity<byte[]> doExport(HttpServletRequest req, Format format,
                                            boolean inline, boolean withPaging, boolean withSheet) {
        ReportQuery q = RequestSupport.query(req);
        Map<String, Object> params = RequestSupport.parameters(req, q);
        byte[] data = exportService.export(RequestSupport.scope(req), q.getFile(), params, format, withPaging, withSheet);

        String ext = extension(format);
        String downloadName = q.getFileName() != null && q.getFileName().trim().length() > 0
                ? q.getFileName() : "weixuan";
        if (!downloadName.toLowerCase().endsWith(ext)) downloadName += ext;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(contentType(format));
        headers.set(HttpHeaders.CONTENT_DISPOSITION,
                (inline ? "inline" : "attachment") + "; filename=\"" + encodeFileName(downloadName) + "\"");
        headers.setContentLength(data.length);
        return new ResponseEntity<byte[]>(data, headers, org.springframework.http.HttpStatus.OK);
    }

    private String extension(Format format) {
        switch (format) {
            case PDF: return ".pdf";
            case WORD: return ".docx";
            case EXCEL: return ".xlsx";
            case EXCEL97: return ".xls";
            default: return "";
        }
    }

    private MediaType contentType(Format format) {
        switch (format) {
            case PDF: return MediaType.APPLICATION_PDF;
            case WORD: return MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            case EXCEL: return MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            case EXCEL97: return MediaType.parseMediaType("application/vnd.ms-excel");
            default: return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    private String encodeFileName(String name) {
        try { return new String(name.getBytes("UTF-8"), "ISO8859-1"); }
        catch (UnsupportedEncodingException e) { return name; }
    }
}
