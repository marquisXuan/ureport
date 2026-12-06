package com.weixuan.report.starter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 报表设计器入口：/weixuan-report 重定向到静态 index.html。
 */
@Controller
public class WeixuanWebEntryController {

    @Value("${weixuan.web-path:/weixuan-report}")
    private String webPath;

    @GetMapping({"${weixuan.web-path:/weixuan-report}", "${weixuan.web-path:/weixuan-report}/"})
    public String index() {
        return "redirect:/" + webPath.replaceAll("^/+|/+$", "") + "/index.html";
    }

    /**
     * SPA history 模式兜底：前端路由（如 /weixuan-report/designer）被直接访问、
     * 刷新或在新标签页打开时，没有对应静态文件，会 404。这里把不带扩展名的路由
     * 转发给 index.html，由前端路由接管；带 "." 的静态资源（assets/*.js、config.js
     * 等）不匹配此规则，仍由静态资源处理器服务。
     */
    @GetMapping("${weixuan.web-path:/weixuan-report}/{path:[^\\.]*}")
    public String spaForward() {
        return "forward:/" + webPath.replaceAll("^/+|/+$", "") + "/index.html";
    }
}
