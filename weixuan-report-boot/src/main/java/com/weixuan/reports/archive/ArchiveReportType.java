package com.weixuan.reports.archive;

/**
 * 内置档案报表类型。
 *
 * <p>code 用于模板中的 Bean 数据集名称与 REST 路径；
 * datasetName 是默认实现按约定读取的 API 数据集名称。</p>
 *
 * @author weixuan
 */
public enum ArchiveReportType {
    FILE_CATALOG("fileCatalog", "文件目录", "file_catalog", "template/archive/file-catalog.weixuan.xml"),
    VOLUME_CATALOG("volumeCatalog", "卷内目录", "volume_catalog", "template/archive/volume-catalog.weixuan.xml"),
    BOX_CATALOG("boxCatalog", "盒内目录", "box_catalog", "template/archive/box-catalog.weixuan.xml"),
    BACKUP_NOTE("backupNote", "备考表", "backup_note", "template/archive/backup-note.weixuan.xml"),
    SPINE_LABEL("spineLabel", "脊背签", "spine_label", "template/archive/spine-label.weixuan.xml"),
    COVER_LABEL("coverLabel", "面签", "cover_label", "template/archive/cover-label.weixuan.xml");

    private final String code;
    private final String title;
    private final String datasetName;
    private final String template;

    ArchiveReportType(String code, String title, String datasetName, String template) {
        this.code = code;
        this.title = title;
        this.datasetName = datasetName;
        this.template = template;
    }

    public String getCode() {
        return code;
    }

    public String getTitle() {
        return title;
    }

    /** 默认实现读取的 API 数据集名称（可在「数据集管理」中按此名称配置） */
    public String getDatasetName() {
        return datasetName;
    }

    /** 内置模板在 classpath 中的路径 */
    public String getTemplate() {
        return template;
    }

    /**
     * 按 code、数据集名称或中文标题解析类型，忽略大小写。
     */
    public static ArchiveReportType fromCode(String value) {
        if (value == null) {
            throw new IllegalArgumentException("档案报表类型不能为空");
        }
        String text = value.trim();
        for (ArchiveReportType type : values()) {
            if (type.code.equalsIgnoreCase(text)
                    || type.datasetName.equalsIgnoreCase(text)
                    || type.title.equals(text)) {
                return type;
            }
        }
        throw new IllegalArgumentException("未知的档案报表类型：" + value);
    }
}
