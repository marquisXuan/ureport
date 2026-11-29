package com.weixuan.reports.font.kaiti;

import com.weixuan.reports.export.pdf.font.FontRegister;

/**
 * @author Jacky.gao
 * @since 2014年5月7日
 */
public class KaiTiFontRegister implements FontRegister {

	public String getFontName() {
		return "楷体";
	}

	public String getFontPath() {
		return "com/weixuan/reports/font/kaiti/SIMKAI.TTF";
	}
}
