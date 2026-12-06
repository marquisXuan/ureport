/*******************************************************************************
 * Copyright 2017 Bstek
 * 
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License.  You may obtain a copy
 * of the License at
 * 
 *   http://www.apache.org/licenses/LICENSE-2.0
 * 
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.  See the
 * License for the specific language governing permissions and limitations under
 * the License.
 ******************************************************************************/
package com.weixuan.reports.definition.dataset;

/**
 * @author Jacky.gao
 * @since 2016年12月30日
 */
public class Field {
	private String name;

	public Field(String name) {
		this.name=name;
	}
	
	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	/** 中文显示名（字段文本），引擎取值仍用 name */
	private String label;
	/** 字段类型：string / number / date / dict */
	private String type;
	/**
	 * 字典指定。字典编码表示按这本字典把编码换成名称；
	 * {@code none} 表示明确不是字典，字段名即使和某本字典相同也不替换；
	 * 空表示自动：只有字段名和字典编码相同时才替换。
	 */
	private String dict;
	/** 格式化模板：日期如 yyyy-MM-dd，数值如 #,##0.00 */
	private String format;
	private boolean visible = true;
	private int order;

	public String getLabel() { return label; }
	public void setLabel(String label) { this.label = label; }
	public String getType() { return type; }
	public void setType(String type) { this.type = type; }
	public String getDict() { return dict; }
	public void setDict(String dict) { this.dict = dict; }
	public String getFormat() { return format; }
	public void setFormat(String format) { this.format = format; }
	public boolean isVisible() { return visible; }
	public void setVisible(boolean visible) { this.visible = visible; }
	public int getOrder() { return order; }
	public void setOrder(int order) { this.order = order; }
}
