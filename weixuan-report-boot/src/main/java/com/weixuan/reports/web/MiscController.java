package com.weixuan.reports.web;

import java.util.Map;

import javax.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.weixuan.reports.service.MiscService;
import com.weixuan.reports.service.dto.ReportQuery;

/**
 * 图片 / 图表 / Excel 导入 REST 接口
 *
 * @author weixuan
 */
@RestController
@RequestMapping("${weixuan.api-prefix:/api/weixuan}")
public class MiscController {
    @Autowired
    private MiscService miscService;

    /** 图片字节 */
    @RequestMapping("/image")
    public ResponseEntity<byte[]> image(@RequestParam(value = "_key", required = false) String key) {
        byte[] data = miscService.loadImage(key);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(data);
    }

    /** 存储图表 base64 数据 */
    @PostMapping("/chart/storeData")
    public void storeChartData(HttpServletRequest req) {
        miscService.storeChartData(RequestSupport.query(req));
    }

    /** Excel 导入为报表 */
    @PostMapping("/import")
    public Map<String, Object> importExcel(HttpServletRequest req,
                                           @RequestParam(value = "_excel_file", required = false) MultipartFile file) {
        return miscService.importExcel(RequestSupport.scope(req), file);
    }
}
