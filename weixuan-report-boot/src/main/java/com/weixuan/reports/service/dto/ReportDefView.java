package com.weixuan.reports.service.dto;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.weixuan.reports.definition.CellDefinition;
import com.weixuan.reports.definition.ColumnDefinition;
import com.weixuan.reports.definition.HeaderFooterDefinition;
import com.weixuan.reports.definition.Paper;
import com.weixuan.reports.definition.ReportDefinition;
import com.weixuan.reports.definition.RowDefinition;
import com.weixuan.reports.definition.datasource.DatasourceDefinition;
import com.weixuan.reports.definition.searchform.SearchForm;

/**
 * 报表定义视图对象（设计器加载报表时返回）
 * 重写自 console 的 ReportDefinitionWrapper，把 cells 转成 cellsMap。
 *
 * @author weixuan
 */
public class ReportDefView {
    private Paper paper;
    private HeaderFooterDefinition header;
    private HeaderFooterDefinition footer;
    private SearchForm searchForm;
    private String searchFormXml;
    private List<RowDefinition> rows;
    private List<ColumnDefinition> columns;
    private List<DatasourceDefinition> datasources;
    private Map<String, CellDefinition> cellsMap = new HashMap<String, CellDefinition>();

    public ReportDefView() {
    }

    public ReportDefView(ReportDefinition report) {
        this.paper = report.getPaper();
        this.header = report.getHeader();
        this.footer = report.getFooter();
        this.searchForm = report.getSearchForm();
        this.searchFormXml = report.getSearchFormXml();
        this.rows = report.getRows();
        this.columns = report.getColumns();
        this.datasources = report.getDatasources();
        for (CellDefinition cell : report.getCells()) {
            cellsMap.put(cell.getRowNumber() + "," + cell.getColumnNumber(), cell);
        }
    }

    public Paper getPaper() { return paper; }
    public HeaderFooterDefinition getHeader() { return header; }
    public HeaderFooterDefinition getFooter() { return footer; }
    public SearchForm getSearchForm() { return searchForm; }
    public String getSearchFormXml() { return searchFormXml; }
    public List<RowDefinition> getRows() { return rows; }
    public List<ColumnDefinition> getColumns() { return columns; }
    public List<DatasourceDefinition> getDatasources() { return datasources; }
    public Map<String, CellDefinition> getCellsMap() { return cellsMap; }
}
