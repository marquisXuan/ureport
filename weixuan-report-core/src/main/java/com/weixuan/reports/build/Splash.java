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
package com.weixuan.reports.build;

/**
 * @author Jacky.gao
 * @since 2017年6月19日
 */
public class Splash {
	public void doPrint(){
		StringBuilder sb=new StringBuilder();
		sb.append("\n");
		sb.append("░██       ░██            ░██░██    ░██                                          ░█████████                                               ░██\n");
		sb.append("░██       ░██                ░██  ░██                                           ░██     ░██                                              ░██\n");
		sb.append("░██  ░██  ░██  ░███████  ░██  ░██░██   ░██    ░██  ░██████   ░████████          ░██     ░██  ░███████  ░████████   ░███████  ░██░████ ░████████\n");
		sb.append("░██ ░████ ░██ ░██    ░██ ░██   ░███    ░██    ░██       ░██  ░██    ░██ ░██████ ░█████████  ░██    ░██ ░██    ░██ ░██    ░██ ░███        ░██\n");
		sb.append("░██░██ ░██░██ ░█████████ ░██  ░██░██   ░██    ░██  ░███████  ░██    ░██         ░██   ░██   ░█████████ ░██    ░██ ░██    ░██ ░██         ░██\n");
		sb.append("░████   ░████ ░██        ░██ ░██  ░██  ░██   ░███ ░██   ░██  ░██    ░██         ░██    ░██  ░██        ░███   ░██ ░██    ░██ ░██         ░██\n");
		sb.append("░███     ░███  ░███████  ░██░██    ░██  ░█████░██  ░█████░██ ░██    ░██         ░██     ░██  ░███████  ░██░█████   ░███████  ░██          ░████\n");
		sb.append("                                                                                                       ░██\n");
		sb.append("                                                                                                       ░██\n");
		sb.append("....................................................................................................\n");
		sb.append(".  薇轩报表是一款国产风格的报表引擎                                 .\n");
		sb.append(".  易用、高性能，提供基于浏览器的报表设计器。                                                   .\n");
		sb.append("....................................................................................................\n");
		System.out.println(sb.toString());
	}
}
