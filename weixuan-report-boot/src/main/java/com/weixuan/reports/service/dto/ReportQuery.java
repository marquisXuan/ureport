package com.weixuan.reports.service.dto;

import java.util.HashMap;
import java.util.Map;

/**
 * 报表查询参数对象
 * 替代原 BaseServletAction.buildParameters(HttpServletRequest)：
 * 下划线开头的是框架参数，其余是传给报表引擎的业务参数。
 *
 * @author weixuan
 */
public class ReportQuery {
    /** 报表文件路径；值 "p" 表示设计器实时预览 */
    private String file;
    /** 页码（1-based；空或 0 表示不分页） */
    private String pageIndex;
    /** 下载文件名 */
    private String fileName;
    /** 工具栏开关串 */
    private String toolbar;
    /** 重新分页的 Paper JSON */
    private String paper;
    /** 图片缓存 key */
    private String key;
    /** 图表 id */
    private String chartId;
    /** 图表 base64 数据 */
    private String base64Data;
    /** 图表宽高 */
    private String width;
    private String height;
    /** 报表标题 */
    private String title;
    /** 传给报表引擎的业务参数（非 _ 开头的请求参数） */
    private final Map<String, Object> parameters = new HashMap<String, Object>();

    public String getFile() {
        return file;
    }

    public void setFile(String file) {
        this.file = file;
    }

    public String getPageIndex() {
        return pageIndex;
    }

    public void setPageIndex(String pageIndex) {
        this.pageIndex = pageIndex;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getToolbar() {
        return toolbar;
    }

    public void setToolbar(String toolbar) {
        this.toolbar = toolbar;
    }

    public String getPaper() {
        return paper;
    }

    public void setPaper(String paper) {
        this.paper = paper;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getChartId() {
        return chartId;
    }

    public void setChartId(String chartId) {
        this.chartId = chartId;
    }

    public String getBase64Data() {
        return base64Data;
    }

    public void setBase64Data(String base64Data) {
        this.base64Data = base64Data;
    }

    public String getWidth() { return width; }
    public void setWidth(String width) { this.width = width; }
    public String getHeight() { return height; }
    public void setHeight(String height) { this.height = height; }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public Map<String, Object> getParameters() {
        return parameters;
    }

    public void addParameter(String name, Object value) {
        this.parameters.put(name, value);
    }
}
