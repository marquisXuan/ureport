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
package com.weixuan.reports.definition.datasource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.weixuan.reports.build.Dataset;
import com.weixuan.reports.definition.dataset.DatasetDefinition;
import com.weixuan.reports.definition.dataset.SqlDatasetDefinition;
import com.weixuan.reports.exception.ReportComputeException;

/**
 * @author Jacky.gao
 * @since 2016年12月27日
 */
public class JdbcDatasourceDefinition implements DatasourceDefinition {
	/**
	 * 「项目默认数据源」兜底：当报表定义里的 JDBC 数据源没有 url / driver 时
	 * （例如报表模块被其它工程引用，复用宿主主 DataSource），由外部注册的
	 * 提供者给出连接。core 不依赖 Spring，由 boot 自动配置注入。
	 */
	private static volatile Supplier<Connection> defaultConnectionProvider;

	public static void setDefaultConnectionProvider(Supplier<Connection> provider) {
		defaultConnectionProvider = provider;
	}

	private String name;
	private String driver;
	private String url;
	private String username;
	private String password;
	private List<DatasetDefinition> datasets;
	
	public List<Dataset> buildDatasets(Connection conn,Map<String,Object> parameters){
		if(datasets==null || datasets.size()==0){
			return null;
		}
		if(conn==null)conn=getConnection();
		List<Dataset> list=new ArrayList<Dataset>();
		try{
			
			for(DatasetDefinition dsDef:datasets){
				SqlDatasetDefinition sqlDataset=(SqlDatasetDefinition)dsDef;
				Dataset ds=sqlDataset.buildDataset(parameters, conn);
				list.add(ds);
			}			
		}finally{
			try {
				conn.close();
			} catch (SQLException e) {
				throw new ReportComputeException(e);
			}
		}
		return list;
	}
	
	private Connection getConnection() {
		try {
			// 未配置连接串：复用宿主项目的主 DataSource（项目默认数据源）
			if (url == null || url.trim().length() == 0) {
				Supplier<Connection> provider = defaultConnectionProvider;
				if (provider == null) {
					throw new IllegalStateException("数据源 [" + name + "] 未配置 JDBC URL，且未注册项目默认数据源");
				}
				Connection conn = provider.get();
				if (conn == null) {
					throw new IllegalStateException("项目默认数据源未提供有效连接");
				}
				return conn;
			}
			Class.forName(driver);
			Connection conn=DriverManager.getConnection(url, username, password);
			return conn;
		} catch (Exception e) {
			throw new ReportComputeException(e);
		}
	}
	
	@Override
	public DatasourceType getType() {
		return DatasourceType.jdbc;
	}
	
	@Override
	public List<DatasetDefinition> getDatasets() {
		return datasets;
	}
	public void setDatasets(List<DatasetDefinition> datasets) {
		this.datasets = datasets;
	}
	@Override
	public String getName() {
		return name;
	}
	public String getDriver() {
		return driver;
	}
	public void setDriver(String driver) {
		this.driver = driver;
	}
	public String getUrl() {
		return url;
	}
	public void setUrl(String url) {
		this.url = url;
	}
	public String getUsername() {
		return username;
	}
	public void setUsername(String username) {
		this.username = username;
	}
	public String getPassword() {
		return password;
	}
	public void setPassword(String password) {
		this.password = password;
	}
	public void setName(String name) {
		this.name = name;
	}
}
