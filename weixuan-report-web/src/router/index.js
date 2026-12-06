import { createRouter, createWebHistory } from 'vue-router'
import Home from '../views/Home.vue'
import Designer from '../views/Designer.vue'
import Preview from '../views/Preview.vue'
import DatasourceManage from '../views/DatasourceManage.vue'
import DatasetManage from '../views/DatasetManage.vue'
import DictManage from '../views/DictManage.vue'
import TemplateManage from '../views/TemplateManage.vue'

const routes = [
  { path: '/', name: 'home', component: Home, meta: { title: '报表管理' } },
  { path: '/datasource', name: 'datasource', component: DatasourceManage, meta: { title: '数据源管理' } },
  { path: '/dataset', name: 'dataset', component: DatasetManage, meta: { title: '数据集管理' } },
  { path: '/dict', name: 'dict', component: DictManage, meta: { title: '字典配置' } },
  { path: '/template', name: 'template', component: TemplateManage, meta: { title: '预置模板' } },
  { path: '/designer', name: 'designer', component: Designer, meta: { title: '报表设计器' } },
  // 纯预览页：业务系统“打印/预览”直接打开这里，只渲染报表 HTML，不加载设计器
  { path: '/preview', name: 'preview', component: Preview, meta: { title: '报表预览' } },
  // 入口控制器会重定向到 /<base>/index.html；直接落到该地址时回到首页，避免空白页
  { path: '/index.html', redirect: '/' }
]

const router = createRouter({
  // base 跟随 Vite 的 base（/weixuan-report/ 或 /），保证部署在子路径下也能默认命中首页
  history: createWebHistory(import.meta.env.BASE_URL),
  routes
})

export default router
