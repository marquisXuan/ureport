<template>
  <div class="preview-page">
    <div class="preview-toolbar">
      <div class="preview-info">
        <span class="preview-title">{{ title }}</span>
        <span class="preview-file" v-if="displayFile">{{ displayFile }}</span>
      </div>
      <div class="preview-actions">
        <button class="btn" @click="reload">↻ 刷新</button>
        <button class="btn" @click="print">🖨 打印</button>
        <span class="toolbar-sep"></span>
        <button class="btn" @click="exportFile('pdf')">📕 PDF</button>
        <button class="btn" @click="exportFile('word')">📘 Word</button>
        <button class="btn" @click="exportFile('excel')">📗 Excel</button>
        <button class="btn" @click="exportFile('excel97')">📙 Excel97</button>
        <span class="toolbar-sep"></span>
        <button class="btn" @click="closeWindow">✕ 关闭</button>
      </div>
    </div>

    <div v-if="pageCount > 1" class="pagination-bar">
      <button :disabled="page <= 1" @click="gotoPage(page - 1)">« 上一页</button>
      <span>第 {{ page }} / {{ pageCount }} 页</span>
      <button :disabled="page >= pageCount" @click="gotoPage(page + 1)">下一页 »</button>
    </div>

    <div class="preview-content" ref="contentRef"></div>
    <div v-if="!loading && !hasContent" class="preview-empty">
      <div class="empty-icon">📄</div>
      <p>没有可预览的内容</p>
      <p class="muted">请从设计器点击"预览报表"，或在 URL 中指定 _u 报表文件</p>
    </div>
    <div v-if="loading" class="loading-mask">加载中…</div>
    <div v-if="error" class="error-banner">{{ error }}</div>
    <div v-if="toast" class="toast">{{ toast }}</div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, nextTick, onBeforeUnmount } from 'vue'
import { useRoute } from 'vue-router'
import { api } from '../api'

let ChartLib = null

const route = useRoute()
const contentRef = ref(null)
const loading = ref(false)
const error = ref('')
const toast = ref('')
const file = ref('')
const page = ref(1)
const pageCount = ref(1)
const hasContent = ref(false)
let params = {}
// 标题优先取宿主传入的 name/_n，否则从报表文件名推导（去掉 db:/classpath: 前缀与 .weixuan.xml 后缀）
const title = computed(() => {
  const t = route.query.name || route.query._n
  if (t) return t
  const f = route.query._u || ''
  return f ? f.replace(/^[^:]+:/, '').replace(/\.weixuan\.xml$/i, '') : '报表预览'
})
const displayFile = computed(() => (route.query._u || '').replace(/^[^:]+:/, ''))
let chartInstances = []

onMounted(() => { load() })
onBeforeUnmount(() => destroyCharts())

function collectParams() {
  params = {}
  for (const [key, value] of Object.entries(route.query)) {
    if (key.startsWith('_') && key !== '_n') continue
    params[key] = value
  }
  file.value = route.query._u || ''
}

async function load() {
  collectParams()
  loading.value = true
  error.value = ''
  destroyCharts()
  try {
    const query = { ...params }
    if (route.query._u) query._u = route.query._u
    if (route.query._p) query._p = route.query._p
    if (page.value > 1) query._i = page.value
    const resp = await api.loadPreviewData(query)
    const data = typeof resp.data === 'string' ? JSON.parse(resp.data) : resp.data

    // 用 DOM 方式注入，保证 style 与 content 都生效
    await nextTick()
    const container = contentRef.value
    if (!container) return
    container.innerHTML = ''
    if (data.style) {
      const styleEl = document.createElement('style')
      styleEl.textContent = data.style
      container.appendChild(styleEl)
    }
    const content = data.html || data.content || ''
    const contentEl = document.createElement('div')
    contentEl.innerHTML = content
    container.appendChild(contentEl)
    hasContent.value = !!content

    if (data.totalPageWithCol) pageCount.value = data.totalPageWithCol
    else if (data.totalPage) pageCount.value = data.totalPage
    else if (data.totalPages) pageCount.value = data.totalPages

    // 渲染图表（chartDatas: [{id, json}]）
    await nextTick()
    renderCharts(data.chartDatas || [])
  } catch (e) {
    error.value = '加载预览失败: ' + (e.response?.data?.message || e.message)
  } finally {
    loading.value = false
  }
}

async function renderCharts(chartDatas) {
  if (!chartDatas.length) return
  if (!ChartLib) {
    const mod = await import('chart.js/auto')
    ChartLib = mod.default
  }
  for (const d of chartDatas) {
    const canvas = document.getElementById(d.id)
    if (!canvas || !d.json) continue
    try {
      const config = parseChartJson(d.json)
      chartInstances.push(new ChartLib(canvas.getContext('2d'), config))
    } catch (e) {
      console.warn('图表渲染失败:', d.id, e)
    }
  }
}

// Chart.js 配置中含函数字符串，需还原为真正的函数
function parseChartJson(json) {
  return JSON.parse(json, (key, value) => {
    if (typeof value === 'string' && value.indexOf('function') > -1) {
      try { return new Function('return (' + value + ')')() } catch (e) { return value }
    }
    return value
  })
}

function destroyCharts() {
  for (const chart of chartInstances) {
    try { chart.destroy() } catch (e) { /* ignore */ }
  }
  chartInstances = []
}

function reload() { page.value = 1; load() }
function closeWindow() { window.close() }
function gotoPage(p) { page.value = p; load() }
function print() { window.print() }
function exportFile(type) {
  const query = { ...params }
  if (route.query._u) query._u = route.query._u
  if (route.query._p) query._p = route.query._p
  window.open(api.exportUrl(type, query), '_blank')
  toast.value = '已打开 ' + type.toUpperCase() + ' 导出'
  setTimeout(() => { toast.value = '' }, 2500)
}
</script>
