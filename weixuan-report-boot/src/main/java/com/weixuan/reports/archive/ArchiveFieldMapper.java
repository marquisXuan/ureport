package com.weixuan.reports.archive;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 档案报表字段归一化。
 *
 * <p>API 数据集返回的 JSON 字段可能是英文、拼音或中文，这里统一补齐标准键名，
 * 模板只按标准键名取值。原始字段会原样保留，方便模板额外展示。</p>
 *
 * @author weixuan
 */
final class ArchiveFieldMapper {

    private ArchiveFieldMapper() {
    }

    static Map<String, Object> normalize(Map<?, ?> raw) {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        if (raw != null) {
            for (Map.Entry<?, ?> entry : raw.entrySet()) {
                if (entry.getKey() != null) {
                    out.put(String.valueOf(entry.getKey()), entry.getValue());
                }
            }
        }
        putAlias(out, raw, "serialNo", "序号", "serial_no", "seq", "sequence", "no");
        putAlias(out, raw, "archiveNo", "档号", "archive_no", "fileNo", "file_no", "danghao");
        putAlias(out, raw, "docNo", "文号", "doc_no", "documentNo", "wenhao");
        putAlias(out, raw, "responsible", "责任者", "responsiblePerson", "author");
        putAlias(out, raw, "title", "题名");
        putAlias(out, raw, "date", "日期", "docDate");
        putAlias(out, raw, "secrecyLevel", "密级", "securityLevel", "secretLevel", "miji");
        putAlias(out, raw, "secrecyPeriod", "保密期限", "securityPeriod", "secrecyTerm");
        putAlias(out, raw, "retentionPeriod", "保管期限", "keepPeriod", "retention");
        putAlias(out, raw, "pageCount", "页数", "pageNum", "pages");
        putAlias(out, raw, "remark", "备注", "note", "memo");
        putAlias(out, raw, "volumeNo", "案卷号", "volume_no", "juanNo");
        putAlias(out, raw, "volumeTitle", "案卷题名", "volume_title", "juanTitle");
        putAlias(out, raw, "inVolumeNo", "卷内序号", "innerNo", "innerSequence");
        putAlias(out, raw, "pageNo", "页号", "page_no");
        putAlias(out, raw, "boxNo", "盒号", "box_no", "heNo");
        putAlias(out, raw, "boxName", "盒名", "box_name", "heName");
        putAlias(out, raw, "fileCount", "本卷件数", "file_count");
        putAlias(out, raw, "totalPages", "总页数", "totalPage", "total_page");
        putAlias(out, raw, "startDate", "起始日期", "beginDate", "fromDate");
        putAlias(out, raw, "endDate", "截止日期", "finishDate", "toDate");
        putAlias(out, raw, "startEndDate", "起止日期");
        putAlias(out, raw, "archiveUnit", "归档单位", "archive_unit");
        putAlias(out, raw, "creator", "立卷人");
        putAlias(out, raw, "creatorDate", "立卷日期");
        putAlias(out, raw, "inspector", "检查人", "checker");
        putAlias(out, raw, "inspectorDate", "检查日期");
        putAlias(out, raw, "reviewer", "审核人");
        putAlias(out, raw, "reviewerDate", "审核日期");
        putAlias(out, raw, "receiver", "接收人");
        putAlias(out, raw, "receiverDate", "接收日期");
        putAlias(out, raw, "fondsNo", "全宗号", "fonds_no");
        putAlias(out, raw, "catalogNo", "目录号", "catalog_no");
        putAlias(out, raw, "year", "年度");
        putAlias(out, raw, "startEndItemNo", "起止件号", "itemNoRange");
        putAlias(out, raw, "fondsName", "全宗名称", "fonds_name");
        putAlias(out, raw, "categoryName", "类目名称", "门类名称", "category_name");
        return out;
    }

    private static void putAlias(Map<String, Object> out, Map<?, ?> raw, String key, String... aliases) {
        if (hasText(out.get(key))) {
            return;
        }
        for (String alias : aliases) {
            if (raw != null && raw.containsKey(alias) && raw.get(alias) != null) {
                out.put(key, raw.get(alias));
                return;
            }
        }
    }

    private static boolean hasText(Object value) {
        return value != null && String.valueOf(value).trim().length() > 0;
    }
}
