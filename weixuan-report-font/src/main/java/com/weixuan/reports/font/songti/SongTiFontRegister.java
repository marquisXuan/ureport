package com.weixuan.reports.font.songti;

import com.weixuan.reports.export.pdf.font.FontRegister;

/**
 * @author Jacky.gao
 * @since 2014年5月7日
 */
public class SongTiFontRegister implements FontRegister {

	public String getFontName() {
		return "宋体";
	}

	public String getFontPath() {
		return "com/weixuan/reports/font/songti/SIMSUN.TTC";
	}
}
