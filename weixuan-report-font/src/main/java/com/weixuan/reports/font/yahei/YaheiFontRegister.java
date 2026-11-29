package com.weixuan.reports.font.yahei;

import com.weixuan.reports.export.pdf.font.FontRegister;

/**
 * @author Jacky.gao
 * @since 2014年5月7日
 */
public class YaheiFontRegister implements FontRegister {

	public String getFontName() {
		return "微软雅黑";
	}

	public String getFontPath() {
		return "com/weixuan/reports/font/yahei/msyh.ttc";
	}
}
