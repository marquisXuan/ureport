package com.weixuan.reports.font.arial;

import com.weixuan.reports.export.pdf.font.FontRegister;


/**
 * @author Jacky.gao
 * @since 2014年5月7日
 */
public class ArialFontRegister implements FontRegister {

	public String getFontName() {
		return "Arial";
	}

	public String getFontPath() {
		return "com/weixuan/reports/font/arial/ARIAL.TTF";
	}
}
