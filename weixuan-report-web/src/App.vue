<template>
  <div class="app-layout" :class="{ 'nav-collapsed': collapsed, 'designer-mode': isFullscreen }">
    <!-- 左侧导航（设计器模式隐藏） -->
    <aside class="app-sidenav">
      <div class="sn-brand">
        <svg class="sn-logo" viewBox="0 0 24 24" aria-hidden="true">
          <path fill="currentColor" d="M12 2.6c-1.5 0-2.4 1.2-2.4 2.6 0 .5.1.9.3 1.3-1.1-.7-2.4-.7-3.2.1-1 1-1 2.5-.1 3.5.4.4.9.7 1.5.8-1.3.4-2.2 1.5-2.2 2.9 0 1.6 1.3 2.9 2.9 2.9.7 0 1.3-.2 1.8-.6-.4 1.3-.1 2.8.9 3.7 1 1 2.6 1 3.6 0 1-.9 1.3-2.4.9-3.7.5.4 1.1.6 1.8.6 1.6 0 2.9-1.3 2.9-2.9 0-1.4-.9-2.5-2.2-2.9.6-.1 1.1-.4 1.5-.8.9-1 .9-2.5-.1-3.5-.8-.8-2.1-.8-3.2-.1.2-.4.3-.8.3-1.3 0-1.4-.9-2.6-2.4-2.6z"/>
          <circle cx="12" cy="12" r="2.4" fill="#fff"/>
        </svg>
        <span class="sn-brand-name">薇轩报表</span>
      </div>

      <nav class="app-nav">
        <div class="sn-group">工作台</div>
        <router-link v-for="m in menus" :key="m.path" :to="m.path" class="sn-item" :class="{ active: isActive(m.path) }" :title="m.label">
          <span class="sn-ico">{{ m.icon }}</span>
          <span class="sn-label">{{ m.label }}</span>
        </router-link>
      </nav>

      <div class="sn-foot">
        <button @click="collapsed = !collapsed" :title="collapsed ? '展开导航' : '收起导航'">
          {{ collapsed ? '»' : '«' }}
        </button>
      </div>
    </aside>

    <!-- 右侧主体 -->
    <div class="app-body">
      <header class="app-topbar" v-if="!isFullscreen">
        <div class="tb-left">
          <button class="tb-ico" @click="collapsed = !collapsed" title="折叠导航">☰</button>
          <button class="tb-ico" @click="reload" title="刷新当前页">⟳</button>
          <span class="tb-crumb">{{ currentTitle }}</span>
        </div>
        <div class="tb-right">
          <select class="tb-lang" v-model="language">
            <option value="zh">中文</option>
            <option value="en">English</option>
          </select>
        </div>
      </header>
      <main class="app-content" :class="{ 'no-pad': isFullscreen }">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

const collapsed = ref(false)
const language = ref('zh')

const menus = [
  { path: '/', label: '报表管理', icon: '▤' },
  { path: '/datasource', label: '数据源管理', icon: '⛁' },
  { path: '/dataset', label: '数据集管理', icon: '◫' },
  { path: '/dict', label: '字典配置', icon: '字' },
  { path: '/template', label: '预置模板', icon: '▧' }
]

const isDesigner = computed(() => route.name === 'designer')
// 设计器与纯预览页都走全屏工作区：隐藏侧边栏与顶栏
const isFullscreen = computed(() => isDesigner.value || route.name === 'preview')
const currentTitle = computed(() => {
  if (route.name === 'designer') return '报表设计器'
  if (route.name === 'preview') return '报表预览'
  const m = menus.find((x) => x.path === route.path)
  return m ? m.label : '薇轩报表'
})

function isActive(path) {
  if (path === '/') return route.path === '/' || route.name === 'designer'
  return route.path === path
}

function reload() {
  // 强制 router-view 重新挂载当前页
  const query = { ...route.query, _t: Date.now() }
  router.replace({ path: route.path, query })
}
</script>
