package com.weixuan.reports.config;

import javax.annotation.PostConstruct;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.weixuan.reports.provider.report.file.FileReportProvider;

/**
 * 根据 weixuan.storage.type 切换存储模式：
 * - db（默认）：禁用 file provider，报表只走数据库
 * - file：保留文件 provider，禁用数据库 provider（回退旧模式）
 */
@Component
public class StorageModeConfig {

    @Value("${weixuan.storage.type:db}")
    private String storageType;

    @Autowired(required = false)
    private FileReportProvider fileReportProvider;

    @PostConstruct
    public void apply() {
        if (fileReportProvider != null) {
            boolean fileMode = "file".equalsIgnoreCase(storageType);
            fileReportProvider.setDisabled(fileMode ? false : true);
        }
    }
}
