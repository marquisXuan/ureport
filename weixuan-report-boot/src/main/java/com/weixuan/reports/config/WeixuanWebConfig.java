package com.weixuan.reports.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web 层配置：前后端分离下的 CORS 跨域支持。
 * 原 RequestHolder 拦截器与 Velocity 页面 / 静态资源映射均已移除——
 * 页面与资源全部由独立的前端工程（weixuan-web）承载。
 *
 * @author weixuan
 */
@Configuration
public class WeixuanWebConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
