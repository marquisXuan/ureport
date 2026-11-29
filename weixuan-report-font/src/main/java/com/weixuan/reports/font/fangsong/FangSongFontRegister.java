package com.weixuan.reports.font.fangsong;

import com.weixuan.reports.export.pdf.font.FontRegister;

/**
 * @author Jacky.gao
 * @since 2014年5月7日
 */
public class FangSongFontRegister implements FontRegister {

	public String getFontName() {
		return "仿宋";
	}

	public String getFontPath() {
		return "com/weixuan/reports/font/fangsong/SIMFANG.TTF";
	}
}
