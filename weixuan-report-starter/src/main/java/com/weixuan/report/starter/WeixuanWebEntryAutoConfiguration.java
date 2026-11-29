package com.weixuan.report.starter;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * starter 自己的自动配置：只负责报表设计器前端入口。
 * 后端自动配置由 weixuan-report-boot 的 spring.factories 提供。
 */
@Configuration
@Import(WeixuanWebEntryController.class)
public class WeixuanWebEntryAutoConfiguration {
}
