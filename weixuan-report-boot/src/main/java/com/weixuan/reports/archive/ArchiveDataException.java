package com.weixuan.reports.archive;

/**
 * 档案报表数据加载异常。
 *
 * @author weixuan
 */
public class ArchiveDataException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public ArchiveDataException(String message) {
        super(message);
    }

    public ArchiveDataException(String message, Throwable cause) {
        super(message, cause);
    }
}
