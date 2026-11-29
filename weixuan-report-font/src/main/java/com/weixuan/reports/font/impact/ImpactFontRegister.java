package com.weixuan.reports.font.impact;

import com.weixuan.reports.export.pdf.font.FontRegister;

/**
 * @author Jacky.gao
 * @since 2014年5月7日
 */
public class ImpactFontRegister implements FontRegister {

	public String getFontName() {
		return "Impact";
	}

	public String getFontPath() {
		return "com/weixuan/reports/font/impact/IMPACT.TTF";
	}
}
