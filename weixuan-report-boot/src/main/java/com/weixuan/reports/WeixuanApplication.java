package com.weixuan.reports;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.PropertySource;

/**
 * 微轩报表后端启动类（独立部署入口）。
 *
 * <p>引擎 Bean、Service 与 Controller 已全部迁移到 {@code WeixuanAutoConfiguration}，
 * 由 spring.factories 自动装配。其他单体项目引入 weixuan-report-boot 依赖后，
 * 不需要也不应该依赖本类；直接使用宿主自己的启动类即可。</p>
 *
 * @author weixuan
 */
@SpringBootApplication
@PropertySource("classpath:weixuan-standalone.properties")
public class WeixuanApplication {

    public static void main(String[] args) {
        SpringApplication.run(WeixuanApplication.class, args);
    }
}
