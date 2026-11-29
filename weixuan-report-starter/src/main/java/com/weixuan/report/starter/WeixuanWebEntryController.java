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
}
