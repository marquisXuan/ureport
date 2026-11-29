package com.weixuan.reports.service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.weixuan.reports.service.dto.ReportQuery;
import com.weixuan.reports.cache.CacheUtils;
import com.weixuan.reports.cache.ResourceCache;
import com.weixuan.reports.chart.ChartData;
import com.weixuan.reports.service.importexcel.ExcelParser;
import com.weixuan.reports.service.importexcel.HSSFExcelParser;
import com.weixuan.reports.service.importexcel.XSSFExcelParser;
import com.weixuan.reports.definition.ReportDefinition;
import com.weixuan.reports.utils.UnitUtils;

/**
 * 杂项服务：图片、图表数据、Excel 导入
 * 重写自 ImageServletAction / ChartServletAction / ImportExcelServletAction。
 *
 * @author weixuan
 */
@Service
public class MiscService {
    private final List<ExcelParser> excelParsers = new ArrayList<ExcelParser>();

    public MiscService() {
        excelParsers.add(new HSSFExcelParser());
        excelParsers.add(new XSSFExcelParser());
    }

    /** 图片字节（替代 ImageServletAction） */
    public byte[] loadImage(String key) {
        if (StringUtils.isBlank(key)) return new byte[0];
        Object obj = ResourceCache.getObject(key);
        if (!(obj instanceof byte[])) return new byte[0];
        return (byte[]) obj;
    }

    /** 存储图表 base64 数据（替代 ChartServletAction.storeData） */
    public void storeChartData(ReportQuery query) {
        if (query.getChartId() == null) return;
        ChartData chartData = CacheUtils.getChartData(query.getChartId());
        if (chartData == null) return;
        String base64 = query.getBase64Data();
        if (base64 != null && base64.startsWith("data:image/png;base64,")) {
            base64 = base64.substring("data:image/png;base64,".length());
        }
        chartData.setBase64Data(base64);
        if (query.getWidth() != null) chartData.setWidth(UnitUtils.pixelToPoint(Integer.valueOf(query.getWidth())));
        if (query.getHeight() != null) chartData.setHeight(UnitUtils.pixelToPoint(Integer.valueOf(query.getHeight())));
    }

    /** Excel 导入为报表定义（替代 ImportExcelServletAction，用 MultipartFile 替代 commons-fileupload） */
    public Map<String, Object> importExcel(String scope, MultipartFile file) {
        Map<String, Object> result = new HashMap<String, Object>();
        ReportDefinition report = null;
        String errorInfo = "请选择一个合法的Excel导入";
        if (file != null && !file.isEmpty()) {
            String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
            if (name.endsWith(".xls") || name.endsWith(".xlsx")) {
                InputStream in = null;
                try {
                    in = file.getInputStream();
                    for (ExcelParser parser : excelParsers) {
                        if (parser.support(name)) {
                            report = parser.parse(in);
                            break;
                        }
                    }
                } catch (Exception e) {
                    errorInfo = e.getMessage();
                } finally {
                    IOUtils.closeQuietly(in);
                }
            }
        }
        if (report != null) {
            result.put("result", true);
            // 导入的报表作为设计器临时模板缓存
            previewCache.put(scope, "classpath:template/template.weixuan.xml", report);
        } else {
            result.put("result", false);
            result.put("errorInfo", errorInfo);
        }
        return result;
    }

    @org.springframework.beans.factory.annotation.Autowired
    private PreviewCacheService previewCache;
}
