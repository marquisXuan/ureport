package com.weixuan.reports.font.timesnewroman;

import com.weixuan.reports.export.pdf.font.FontRegister;

/**
 * @author Jacky.gao
 * @since 2014年5月7日
 */
public class TimesNewRomanFontRegister implements FontRegister {

	public String getFontName() {
		return "Times New Roman";
	}

	public String getFontPath() {
		return "com/weixuan/reports/font/timesnewroman/TIMES.TTF";
	}
}
