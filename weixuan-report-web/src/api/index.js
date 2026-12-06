/**
 * 后端 API 封装
 * 所有请求指向 /api/weixuan/**，由 Vite 代理或生产环境 Nginx 转发到 Spring Boot
 * @author weixuan
 */
import axios from 'axios'

// 运行时可由宿主页面注入 window.__WEIXUAN_API_BASE__ 覆盖，便于嵌入不同 context-path 的项目
const BASE = (typeof window !== 'undefined' && window.__WEIXUAN_API_BASE__)
  || import.meta.env.VITE_WEIXUAN_API_BASE
  || '/api/weixuan'

const http = axios.create({
  baseURL: BASE,
  timeout: 30000
})

// form 编码辅助
const form = (obj) => {
  const params = new URLSearchParams()
  for (const key of Object.keys(obj)) {
    if (obj[key] !== undefined && obj[key] !== null) params.append(key, obj[key])
  }
  return params
}

export const api = {
  // ============ 设计器 ============
  loadReport: (file) => http.post('/designer/loadReport', form({ file })),
  saveReportFile: (file, content, reportType) => http.post('/designer/saveReportFile', form({ file, content, reportType })),
  deleteReportFile: (file) => http.post('/designer/deleteReportFile', form({ file })),
  loadReportProviders: () => http.get('/designer/loadReportProviders'),
  savePreviewData: (content) => http.post('/designer/savePreviewData', form({ content })),
  scriptValidation: (content) => http.post('/designer/scriptValidation', form({ content })),
  conditionScriptValidation: (content) => http.post('/designer/conditionScriptValidation', form({ content })),
  parseDatasetName: (expr) => http.post('/designer/parseDatasetName', form({ expr })),

  // ============ 数据源 ============
  loadBuildinDatasources: () => http.get('/datasource/loadBuildinDatasources'),
  loadMethods: (beanId) => http.get('/datasource/loadMethods', { params: { beanId } }),
  buildClass: (clazz) => http.get('/datasource/buildClass', { params: { clazz } }),
  buildDatabaseTables: (params) => http.post('/datasource/buildDatabaseTables', form(params)),
  buildFields: (params) => http.post('/datasource/buildFields', form(params)),
  previewData: (params) => http.post('/datasource/previewData', form(params)),
  testConnection: (params) => http.post('/datasource/testConnection', form(params)),

  // ============ 预览 ============
  loadPreviewData: (params) => http.get('/preview/loadData', { params }),
  loadPrintPages: (params) => http.post('/preview/loadPrintPages', form(params)),
  loadPagePaper: (params) => http.get('/preview/loadPagePaper', { params }),

  // ============ 元数据管理（数据源 / 数据集）============
  listDatasources: () => http.get('/meta/datasources'),
  saveDatasource: (item) => http.post('/meta/datasource/save', item),
  deleteDatasource: (id) => http.post('/meta/datasource/delete', form({ id })),
  testDatasource: (param) => http.post('/meta/datasource/test', param),
  datasourceTables: (param) => http.post('/meta/datasource/tables', param),
  buildinNames: () => http.get('/meta/buildinNames'),

  listDicts: () => http.get('/meta/dict'),
  saveDict: (item) => http.post('/meta/dict/save', item),
  deleteDict: (id) => http.post('/meta/dict/delete', { id }),
  testDict: (item) => http.post('/meta/dict/test', item),
  browseDict: (item) => http.post('/meta/dict/browse', item),
  listDictTypes: (item) => http.post('/meta/dict/types', item),

  listDatasets: () => http.get('/meta/datasets'),
  saveDataset: (item) => http.post('/meta/dataset/save', item),
  deleteDataset: (id) => http.post('/meta/dataset/delete', form({ id })),
  datasetFields: (param) => http.post('/meta/dataset/fields', param),
  datasetPreview: (param) => http.post('/meta/dataset/preview', param),

  // API 数据源
  apiTest: (param) => http.post('/meta/api/test', param),
  apiFields: (param) => http.post('/meta/api/fields', param),
  apiPreview: (param) => http.post('/meta/api/preview', param),

  // JDBC 驱动目录
  drivers: () => http.get('/meta/drivers'),
  driverDir: () => http.get('/meta/driverDir'),

  // 数据库类型元数据（快捷生成 JDBC URL）/ 宿主项目默认数据源
  // 旧后端没有这两个接口时前端有兜底，不影响使用
  dbTypes: () => http.get('/meta/dbTypes'),
  defaultDatasource: () => http.get('/meta/defaultDatasource'),

  // ============ 企业级管理（版本 / 日志 / 用户 / 角色 / 分类 / 标签）============
  adminSchema: () => http.get('/admin/schema'),
  adminVersions: (report) => http.get('/admin/versions', { params: { report } }),
  adminVersionContent: (report, version) => http.post('/admin/version/content', form({ report, version })),
  adminRollback: (report, version) => http.post('/admin/rollback', form({ report, version })),
  adminLogs: (params = {}) => http.get('/admin/logs', { params }),

  adminReportDatasets: (report) => http.get('/admin/reportDatasets', { params: { report } }),
  adminBindDataset: (report, datasetId, scope = 'global') => http.post('/admin/bindDataset', form({ report, datasetId, scope })),
  adminUnbindDataset: (report, datasetId) => http.post('/admin/unbindDataset', form({ report, datasetId })),

  adminUsers: () => http.get('/admin/users'),
  saveUser: (item) => http.post('/admin/user/save', item),
  deleteUser: (id) => http.post('/admin/user/delete', form({ id })),
  assignRole: (userId, roleId) => http.post('/admin/user/role', form({ userId, roleId })),
  rolesOfUser: (userId) => http.get('/admin/user/roles', { params: { userId } }),

  adminRoles: () => http.get('/admin/roles'),
  saveRole: (item) => http.post('/admin/role/save', item),
  deleteRole: (id) => http.post('/admin/role/delete', form({ id })),

  adminCategories: () => http.get('/admin/categories'),
  saveCategory: (item) => http.post('/admin/category/save', item),
  deleteCategory: (id) => http.post('/admin/category/delete', form({ id })),
  setReportCategory: (report, categoryId) => http.post('/admin/report/category', form({ report, categoryId })),

  adminTags: (report) => http.get('/admin/tags', { params: { report } }),
  addTag: (report, tag) => http.post('/admin/tag/add', form({ report, tag })),
  removeTag: (report, tag) => http.post('/admin/tag/remove', form({ report, tag })),

  /** 导入 Excel 为报表（返回 { result, errorInfo? }） */
  importExcel: (file) => {
    const data = new FormData()
    data.append('_excel_file', file)
    return http.post('/import', data)
  },

  /** 导出文件 URL（用 window.open 或 a 标签下载） */
  exportUrl: (type, params = {}) => {
    const query = new URLSearchParams(params).toString()
    return `${BASE}/${type}${query ? '?' + query : ''}`
  }
}

export default api
