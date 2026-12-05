package com.weixuan.reports.archive;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 档案报表数据：表头/表单字段 + 明细行。
 *
 * <p>字段统一使用下列键名，模板与调用方按这些键取值：</p>
 * <ul>
 *   <li>文件目录：serialNo, archiveNo, docNo, responsible, title, date,
 *       secrecyLevel, secrecyPeriod, retentionPeriod, pageCount, remark</li>
 *   <li>卷内目录：volumeNo, volumeTitle, serialNo, inVolumeNo, docNo, responsible,
 *       title, date, pageNo, secrecyLevel, secrecyPeriod, remark</li>
 *   <li>盒内目录：boxNo, boxName, serialNo, inVolumeNo, docNo, responsible,
 *       title, date, pageNo, secrecyLevel, secrecyPeriod, remark</li>
 *   <li>备考表：fileCount, totalPages, startDate, endDate, retentionPeriod,
 *       secrecyLevel, archiveUnit, volumeNo, creator, creatorDate, inspector,
 *       inspectorDate, reviewer, reviewerDate, receiver, receiverDate</li>
 *   <li>脊背签：fondsNo, catalogNo, volumeNo, boxNo, year, retentionPeriod,
 *       secrecyLevel, startEndItemNo, volumeTitle</li>
 *   <li>面签：fondsName, categoryName, volumeTitle, startDate, endDate,
 *       retentionPeriod, fileCount, totalPages, archiveNo, secrecyLevel, secrecyPeriod</li>
 * </ul>
 *
 * @author weixuan
 */
public class ArchiveReportData {
    private Map<String, Object> header = new LinkedHashMap<String, Object>();
    private List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();

    public ArchiveReportData() {
    }

    public ArchiveReportData(Map<String, Object> header, List<Map<String, Object>> rows) {
        this.header = header == null ? new LinkedHashMap<String, Object>() : header;
        this.rows = rows == null ? new ArrayList<Map<String, Object>>() : rows;
    }

    public Map<String, Object> getHeader() {
        return header;
    }

    public void setHeader(Map<String, Object> header) {
        this.header = header == null ? new LinkedHashMap<String, Object>() : header;
    }

    public List<Map<String, Object>> getRows() {
        return rows;
    }

    public void setRows(List<Map<String, Object>> rows) {
        this.rows = rows == null ? new ArrayList<Map<String, Object>>() : rows;
    }
}
