<template>
  <div class="pm-mask" @click.self="$emit('close')">
    <div class="pm-dialog">
      <div class="pm-head">
        <span>报表预览</span>
        <div class="pm-head-actions">
          <button @click="reload">↻ 刷新</button>
          <button @click="printPage">🖨 打印</button>
          <span class="pm-sep"></span>
          <button @click="exportFile('pdf')">PDF</button>
          <button @click="exportFile('word')">Word</button>
          <button @click="exportFile('excel')">Excel</button>
          <span class="pm-sep"></span>
          <button class="pm-close" @click="$emit('close')">×</button>
        </div>
      </div>

      <div v-if="pageCount > 1" class="pm-pager">
        <button :disabled="page <= 1" @click="gotoPage(page - 1)">« 上一页</button>
        <span>第 {{ page }} / {{ pageCount }} 页</span>
        <button :disabled="page >= pageCount" @click="gotoPage(page + 1)">下一页 »</button>
      </div>

      <div class="pm-body">
        <div v-if="loading" class="pm-state">正在生成预览…</div>
        <div v-if="error" class="pm-state pm-error">{{ error }}</div>
        <div v-if="!loading && !hasContent && !error" class="pm-state">没有可预览的内容</div>
        <div ref="contentRef" class="pm-content"></div>
      </div>

      <div v-if="toast" class="pm-toast">{{ toast }}</div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick, onBeforeUnmount } from 'vue'
import { api } from '../../api'

const props = defineProps({ xml: { type: String, default: '' } })
const emit = defineEmits(['close'])

const contentRef = ref(null)
const loading = ref(false)
const error = ref('')
const toast = ref('')
const hasContent = ref(false)
const page = ref(1)
const pageCount = ref(1)
let chartInstances = []
let ChartLib = null

async function load() {
  loading.value = true
  error.value = ''
  destroyCharts()
  try {
    // 1) 保存当前设计内容为预览缓存
    if (props.xml) await api.savePreviewData(props.xml)
    // 2) 拉取渲染数据（固定使用 p 这个 key）
    const query = { _u: 'p' }
    if (page.value > 1) query._i = page.value
    const resp = await api.loadPreviewData(query)
    const data = typeof resp.data === 'string' ? JSON.parse(resp.data) : resp.data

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
    else pageCount.value = 1

    await nextTick()
    await renderCharts(data.chartDatas || [])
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
    const canvas = contentRef.value?.querySelector('#' + CSS.escape(d.id))
    if (!canvas || !d.json) continue
    try {
      const config = parseChartJson(d.json)
      chartInstances.push(new ChartLib(canvas.getContext('2d'), config))
    } catch (e) { console.warn('图表渲染失败:', d.id, e) }
  }
}

function parseChartJson(json) {
  return JSON.parse(json, (key, value) => {
    if (typeof value === 'string' && value.indexOf('function') > -1) {
      try { return new Function('return (' + value + ')')() } catch (e) { return value }
    }
    return value
  })
}

function destroyCharts() {
  for (const chart of chartInstances) { try { chart.destroy() } catch (e) { /* ignore */ } }
  chartInstances = []
}

function reload() { page.value = 1; load() }
function gotoPage(p) { page.value = p; load() }
function printPage() { window.print() }

function exportFile(type) {
  window.open(api.exportUrl(type, { _u: 'p' }), '_blank')
  toast.value = '已打开 ' + type.toUpperCase() + ' 导出'
  setTimeout(() => { toast.value = '' }, 2500)
}

onMounted(load)
onBeforeUnmount(destroyCharts)
</script>
