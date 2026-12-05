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
package com.weixuan.reports.provider.report.classpath;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.core.io.Resource;

import com.weixuan.reports.exception.ReportException;
import com.weixuan.reports.provider.report.ReportFile;
import com.weixuan.reports.provider.report.ReportProvider;

/**
 * @author Jacky.gao
 * @since 2016年12月4日
 */
public class ClasspathReportProvider implements ReportProvider,ApplicationContextAware{
	private ApplicationContext applicationContext;
	@Override
	public InputStream loadReport(String file) {
		File sourceFile=findSourceFile(file);
		if(sourceFile!=null){
			try {
				return new FileInputStream(sourceFile);
			} catch (IOException e) {
				throw new ReportException(e);
			}
		}
		Resource resource=applicationContext.getResource(file);
		try {
			return resource.getInputStream();
		} catch (IOException e) {
			String newFileName=null;
			if(file.startsWith("classpath:")){
				newFileName="classpath*:"+file.substring(10,file.length());
			}else if(file.startsWith("classpath*:")){
				newFileName="classpath:"+file.substring(11,file.length());
			}
			if(newFileName!=null){
				try{
					return applicationContext.getResource(file).getInputStream();					
				}catch(IOException ex){
					throw new ReportException(e);
				}				
			}
			throw new ReportException(e);
		}
	}
	
	@Override
	public String getPrefix() {
		return "classpath";
	}
	
	@Override
	public void deleteReport(String file) {
	}
	
	@Override
	public void saveReport(String file,String content) {
		File target=findSourceFile(file);
		if(target==null){
			try {
				Resource resource=applicationContext.getResource(file);
				File classpathFile=resource.getFile();
				if(classpathFile.isFile()) target=classpathFile;
			} catch (IOException ignore) {
				// jar 中的资源没有对应的磁盘文件，由下方给出只读提示。
			}
		}
		if(target==null){
			throw new ReportException("内置模板当前位于只读 jar 中，请使用另存为。开发时请从源码工程启动，或配置 weixuan.classpath-report-source-dir 指向源码 resources 目录。");
		}
		if(!target.canWrite()){
			throw new ReportException("内置模板文件不可写，请使用另存为："+target.getAbsolutePath());
		}
		try {
			Files.write(target.toPath(),content.getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			throw new ReportException(e);
		}
	}

	/** 开发环境优先读写源码资源，避免修改 target/classes 或尝试写入 jar。 */
	private File findSourceFile(String file) {
		String relativeFile=getRelativePath(file);
		String configuredDir=applicationContext.getEnvironment().getProperty("weixuan.classpath-report-source-dir");
		if(configuredDir!=null && configuredDir.trim().length()>0){
			File sourceFile=resolveFile(new File(configuredDir.trim()),relativeFile);
			if(sourceFile.isFile()) return sourceFile;
		}
		try {
			File classpathFile=applicationContext.getResource(file).getFile();
			File sourceFile=mapTargetClassesToSource(classpathFile,relativeFile);
			if(sourceFile!=null && sourceFile.isFile()) return sourceFile;
		} catch (IOException ignore) {
			// 可执行 jar 运行时再按工作目录寻找源码工程。
		}
		String userDir=System.getProperty("user.dir");
		if(userDir!=null && userDir.trim().length()>0){
			File projectDir=new File(userDir);
			File[] sourceDirs={
					new File(projectDir,"src/main/resources"),
					new File(projectDir,"weixuan-report-boot/src/main/resources")
			};
			for(File sourceDir:sourceDirs){
				File sourceFile=resolveFile(sourceDir,relativeFile);
				if(sourceFile.isFile()) return sourceFile;
			}
		}
		return null;
	}

	private File mapTargetClassesToSource(File classpathFile,String relativeFile) {
		String marker=File.separator+"target"+File.separator+"classes"+File.separator;
		String path=classpathFile.getAbsolutePath();
		int index=path.indexOf(marker);
		if(index<0) return null;
		File moduleDir=new File(path.substring(0,index));
		return resolveFile(new File(moduleDir,"src/main/resources"),relativeFile);
	}

	private File resolveFile(File root,String relativeFile) {
		Path rootPath=root.toPath().toAbsolutePath().normalize();
		Path filePath=rootPath.resolve(relativeFile).normalize();
		if(!filePath.startsWith(rootPath)){
			throw new ReportException("非法报表文件路径："+relativeFile);
		}
		return filePath.toFile();
	}

	private String getRelativePath(String file) {
		String path;
		if(file.startsWith("classpath*:")){
			path=file.substring(11);
		}else if(file.startsWith("classpath:")){
			path=file.substring(10);
		}else{
			throw new ReportException("不是有效的 classpath 报表文件："+file);
		}
		while(path.startsWith("/")) path=path.substring(1);
		if(path.length()==0) throw new ReportException("报表文件路径不能为空。");
		return path;
	}
	@Override
	public List<ReportFile> getReportFiles() {
		return null;
	}
	
	@Override
	public boolean disabled() {
		return false;
	}
	
	@Override
	public String getName() {
		return null;
	}
	
	@Override
	public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
		this.applicationContext=applicationContext;
	}
}
