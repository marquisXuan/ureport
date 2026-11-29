<template>
  <div class="designer-page">
    <div class="designer-topbar">
      <div class="designer-title">
        <span class="dt-logo">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
            <rect x="3" y="3" width="18" height="18" rx="2"/><path d="M3 9h18M9 9v12"/>
          </svg>
        </span>
        <input v-model="reportTitle" class="title-input" placeholder="未命名报表" title="报表名称" />
        <span class="save-status" :class="{ dirty: store.dirty }">{{ store.dirty ? '● 未保存' : '✓ 已保存' }}</span>
      </div>
    </div>

    <DesignerToolbar @action="handleAction" />

    <div class="designer-workspace">
      <DatasetPanel @bind="bindDataset" @saved="onDatasetSaved" />
      <div class="canvas-area">
        <ReportGrid ref="grid" @prompt-size="onPromptSize" @field-drop="onFieldDrop" />
      </div>
      <PropertyPanel @change="onPropertyChange" />
    </div>

    <Dialogs
      :dialog="dialog"
      :size-info="sizeInfo"
      @close="dialog = null"
      @opened="openReport"
      @saved="saveAs"
      @notify="notify"
    />

    <!-- 内置预览弹窗 -->
    <PreviewModal v-if="showPreview" :xml="buildXml()" @close="showPreview = false" />

    <!-- 超链接弹窗 -->
    <div v-if="linkDialog" class="link-mask" @click.self="linkDialog = false">
      <div class="link-dialog">
        <div class="link-head"><b>设置超链接</b><button @click="linkDialog = false">✕</button></div>
        <div class="link-body">
          <div class="link-row"><label>链接地址</label><input v-model="linkForm.url" placeholder="http://... 或 ${表达式}" /></div>
          <div class="link-row"><label>打开方式</label>
            <select v-model="linkForm.target"><option value="_self">当前窗口 _self</option><option value="_blank">新窗口 _blank</option></select>
          </div>
          <div class="link-row"><label>链接参数（可选）</label>
            <div class="link-params">
              <div v-for="(p, i) in linkForm.params" :key="i" class="link-param">
                <input v-model="p.name" placeholder="参数名" /><input v-model="p.value" placeholder="值" /><button @click="linkForm.params.splice(i,1)">✕</button>
              </div>
              <button class="hp-btn" @click="linkForm.params.push({name:'',value:''})">＋ 添加参数</button>
            </div>
          </div>
        </div>
        <div class="link-foot"><button class="hp-btn" @click="linkDialog = false">取消</button><button class="hp-btn primary" @click="saveHyperlink">确定</button></div>
      </div>
    </div>

    <div v-if="store.message" class="toast">{{ store.message }}</div>
    <div v-if="toast" class="toast">{{ toast }}</div>
    <div v-if="store.loading" class="loading-mask">加载中…</div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useReportStore } from '../stores/report'
import { tableToXml } from '../utils/serializer'
import { cssToRgb } from '../utils/reportModel'
import { api } from '../api'
import DesignerToolbar from '../components/designer/DesignerToolbar.vue'
import DatasetPanel from '../components/designer/DatasetPanel.vue'
import ReportGrid from '../components/designer/ReportGrid.vue'
import PropertyPanel from '../components/designer/PropertyPanel.vue'
import Dialogs from '../components/designer/Dialogs.vue'
import PreviewModal from '../components/designer/PreviewModal.vue'

const route = useRoute()
const router = useRouter()
const store = useReportStore()
const dialog = ref(null)
const sizeInfo = ref(null)
const toast = ref('')
const reportTitle = ref('未命名报表')
const grid = ref(null)
const showPreview = ref(false)
const linkDialog = ref(false)
const linkForm = ref({ url: '', target: '_self', params: [] })
let clipboardCell = null   // 复制的单元格
let formatBrush = null     // 格式刷缓存

const notify = (msg) => { toast.value = msg; setTimeout(() => { toast.value = '' }, 3000) }

// 格式刷：复制格式后，选中新单元格时自动应用一次
watch(() => store.selected, (val) => {
  if (formatBrush && val) {
    store.updateCell({ cellStyle: JSON.parse(JSON.stringify(formatBrush)) })
    formatBrush = null
    notify('✓ 格式已应用')
  }
})

onMounted(async () => {
  const q = route.query
  const file = q._u
  if (file) {
    try {
      await store.load(file)
      // 优先使用传入的友好名称，否则用文件名（去掉扩展名）
      const fileNameOnly = (file.split('/').pop() || file).replace(/\.weixuan\.xml$/i, '')
      reportTitle.value = q.name || fileNameOnly
      // 从模板进入时，清掉文件名，强制用户另存为，避免覆盖模板
      if (q.fromTemplate === '1') store.fileName = ''
    } catch (e) { notify('加载报表失败: ' + e.message) }
  } else {
    store.newReport()
  }
  // 从报表管理点"预览"进入时，打开内置预览弹窗
  if (q.preview === '1') {
    setTimeout(() => { showPreview.value = true }, 300)
  }
  window.addEventListener('keydown', onKeydown)
})
onUnmounted(() => window.removeEventListener('keydown', onKeydown))

const onKeydown = (e) => {
  const ctrl = e.ctrlKey || e.metaKey
  if (!ctrl) return
  // Ctrl+A / Ctrl+S 在文本输入框内交给浏览器/页面自身处理，避免打断输入
  const t = e.target
  const editingText = t && (t.tagName === 'INPUT' || t.tagName === 'TEXTAREA' || t.isContentEditable)
  const key = e.key.toLowerCase()
  if (key === 's') {
    if (editingText) return
    e.preventDefault(); save()
  } else if (key === 'a') {
    if (editingText) return
    e.preventDefault(); store.selectAll()
  } else if (key === 'z') { e.preventDefault(); store.undo() }
  else if (key === 'y') { e.preventDefault(); store.redo() }
}

// ============ 保存 ============
function buildXml() {
  return tableToXml(store.report, store.merges, store.rowBands)
}
async function save() {
  if (!store.fileName || store.fileName.startsWith('classpath:')) {
    // 内置报表（classpath:）是只读模板，后端 saveReport 为空实现，必须另存为才能保存
    if (store.fileName?.startsWith('classpath:')) {
      notify('内置报表为只读模板，请另存为后再保存')
    }
    dialog.value = 'saveAs'
    return
  }
  try {
    await store.save(store.fileName, buildXml())
    notify('✓ 保存成功')
  } catch (e) { notify('保存失败: ' + (e.response?.data?.message || e.message)) }
}
async function saveAs(file) {
  try {
    await store.save(file, buildXml())
    reportTitle.value = file.split('/').pop() || file
    notify('✓ 已保存为 ' + file)
  } catch (e) { notify('保存失败: ' + (e.response?.data?.message || e.message)) }
}
async function openReport(file) {
  try { await store.load(file); reportTitle.value = file.split('/').pop() || file }
  catch (e) { notify('打开失败: ' + e.message) }
}

// ============ 预览（内置弹窗）============
function goPreview() {
  if (store.loading) return
  showPreview.value = true
}

// ============ 工具栏动作 ============
function handleAction(action, arg) {
  const cell = store.selectedCell
  switch (action) {
    case 'preview': goPreview(); break
    case 'hyperlink': openHyperlink(); break
    case 'new':
      if (store.dirty && !confirm('当前报表未保存，确定新建吗？')) return
      store.newReport(); reportTitle.value = '未命名报表'; break
    case 'open': dialog.value = 'open'; break
    case 'save': save(); break
    case 'saveAs': dialog.value = 'saveAs'; break
    case 'undo': store.undo(); break
    case 'redo': store.redo(); break
    case 'copy':
      clipboardCell = cell ? JSON.parse(JSON.stringify(cell)) : null
      notify(clipboardCell ? '✓ 已复制单元格' : '请先选择单元格')
      break
    case 'paste':
      if (!clipboardCell) { notify('剪贴板为空，请先复制'); break }
      store.pasteCell(clipboardCell)
      notify('✓ 已粘贴')
      break
    case 'formatPainter':
      if (!cell) { notify('请先选择单元格'); break }
      formatBrush = JSON.parse(JSON.stringify(cell.cellStyle || {}))
      notify('✓ 已复制格式，请选择目标单元格应用')
      break
    case 'fontSizeDelta': {
      const cur = parseInt(cell?.cellStyle?.fontSize || 9)
      store.updateCell({ cellStyle: { fontSize: Math.max(6, Math.min(72, cur + arg)) } })
      break
    }
    case 'format': store.updateCell({ cellStyle: { format: arg } }); break
    case 'type': store.changeCellValueType(arg); break
    case 'validateExpr':
      api.scriptValidation(cell?.value?.value || '').then((resp) => {
        const errs = resp.data
        notify(Array.isArray(errs) && errs.length ? '✗ 表达式有语法错误' : '✓ 表达式语法正确')
      }).catch(() => notify('校验失败'))
      break
    case 'merge': store.mergeSelection(); break
    case 'mergeCenter': store.mergeSelection(); store.updateCell({ cellStyle: { align: 'center', valign: 'middle' } }); break
    case 'unmerge': store.unmergeSelection(); break
    case 'alignLeft': store.updateCell({ cellStyle: { align: 'left' } }); break
    case 'alignCenter': store.updateCell({ cellStyle: { align: 'center' } }); break
    case 'alignRight': store.updateCell({ cellStyle: { align: 'right' } }); break
    case 'valignTop': store.updateCell({ cellStyle: { valign: 'top' } }); break
    case 'valignMiddle': store.updateCell({ cellStyle: { valign: 'middle' } }); break
    case 'valignBottom': store.updateCell({ cellStyle: { valign: 'bottom' } }); break
    case 'bold': store.updateCell({ cellStyle: { bold: !cell?.cellStyle?.bold } }); break
    case 'italic': store.updateCell({ cellStyle: { italic: !cell?.cellStyle?.italic } }); break
    case 'underline': store.updateCell({ cellStyle: { underline: !cell?.cellStyle?.underline } }); break
    case 'fontFamily': store.updateCell({ cellStyle: { fontFamily: arg } }); break
    case 'fontSize': store.updateCell({ cellStyle: { fontSize: parseInt(arg) } }); break
    case 'forecolor': store.updateCell({ cellStyle: { forecolor: cssToRgb(arg) } }); break
    case 'bgcolor': store.updateCell({ cellStyle: { bgcolor: cssToRgb(arg) } }); break
    case 'border': store.applyBorder(arg); break
    case 'borderGrid': store.applyBorderToAll(); break
    case 'borderAll': store.applyBorder('all'); break
    case 'borderOuter': store.applyBorder('outer'); break
    case 'borderNone': store.applyBorder('none'); break
    case 'borderColor': {
      const color = cssToRgb(arg)
      for (const side of ['left', 'right', 'top', 'bottom']) store.setCellBorder(side, 'color', color)
      break
    }
    case 'dataType': store.updateCell({ dataType: arg }); break
    case 'setFormula': {
      const v = store.selectedCell?.value
      if (v && (v.type === 'simple' || v.type === 'expression')) store.updateCellValueField('value', arg)
      break
    }
    case 'expandRight': store.updateCell({ expand: 'Right' }); break
    case 'expandDown': store.updateCell({ expand: 'Down' }); break
    case 'expandNone': store.updateCell({ expand: 'None' }); break
    case 'insertRowAbove': store.insertRow(store.selected?.row ?? 0, 1, false); break
    case 'insertRowBelow': store.insertRow(store.selected?.row ?? 0, 1, true); break
    case 'insertColLeft': store.insertCol(store.selected?.col ?? 0, 1, false); break
    case 'insertColRight': store.insertCol(store.selected?.col ?? 0, 1, true); break
    case 'deleteRow': store.deleteRow(store.selected?.row ?? 0, 1); break
    case 'deleteCol': store.deleteCol(store.selected?.col ?? 0, 1); break
    case 'settings': dialog.value = 'settings'; break
    case 'preview': goPreview(); break
  }
}

function onPromptSize(type, index) {
  sizeInfo.value = { type, index }
  dialog.value = 'size'
}
function onPropertyChange() { /* 属性面板直接改数据，此处可扩展 */ }

// ============ 超链接 ============
function openHyperlink() {
  if (!store.selected) { notify('请先选中一个单元格'); return }
  const c = store.selectedCell || {}
  linkForm.value = {
    url: c.linkUrl || '',
    target: c.linkTargetWindow || '_self',
    params: (c.linkParameters || []).map((p) => ({ name: p.name, value: p.value || '' }))
  }
  linkDialog.value = true
}
function saveHyperlink() {
  const params = linkForm.value.params.filter((p) => p.name)
  store.updateCell({
    linkUrl: linkForm.value.url,
    linkTargetWindow: linkForm.value.target,
    linkParameters: params.map((p) => ({ name: p.name, value: p.value || '' }))
  })
  linkDialog.value = false
  notify('超链接已设置')
}

// ============ 数据集改动后自动持久化报表 ============
async function onDatasetSaved() {
  if (!store.fileName || store.fileName.startsWith('classpath:')) {
    notify('数据集已添加，请先「另存为」保存报表，否则下次打开会丢失')
    return
  }
  try {
    await store.save(store.fileName, buildXml())
    notify('数据集已保存并写入报表')
  } catch (e) {
    notify('数据集已添加，但报表保存失败：' + (e.response?.data?.message || e.message))
  }
}

// ============ 字段拖拽到单元格 ============
async function onFieldDrop(payload, row, col) {
  if (payload.global) {
    const exists = (store.report.datasources || []).some((ds) => (ds.datasets || []).some((x) => x.name === payload.datasetName))
    if (!exists) await store.syncMetaDatasets()
  }
  store.bindFieldToCell(row, col, payload)
  const name = colName(col) + (row + 1)
  notify('已绑定 ' + payload.datasetName + '.' + payload.property + ' → ' + name)
}
function colName(c) {
  let n = ''
  let x = c
  do { n = String.fromCharCode(65 + (x % 26)) + n; x = Math.floor(x / 26) - 1 } while (x >= 0)
  return n
}

// ============ 数据集绑定到选中单元格 ============
function bindDataset(d) {
  if (!store.selected) { notify('请先选中一个单元格'); return }
  if (!d.name) { notify('数据集名称为空'); return }
  // 全局数据集：先确保报表内嵌其定义，保证序列化后预览能出数
  if (d._global) {
    const exists = (store.report.datasources || []).some((ds) => (ds.datasets || []).some((x) => x.name === d.name))
    if (!exists) store.syncMetaDatasets()
  }
  store.changeCellValueType('dataset')
  const firstField = d._dataset?.fields?.[0] || null
  const property = typeof firstField === 'string' ? firstField : (firstField?.name || '')
  store.updateCellValueField('datasetName', d.name)
  store.updateCellValueField('property', property)
  // 字段格式化写入单元格样式，引擎渲染时按日期/数值格式化（真正生效）
  const fmt = (typeof firstField === 'object' && firstField?.format) ? firstField.format : ''
  if (fmt) store.updateCell({ cellStyle: { format: fmt } })
  store.updateCell({ expand: 'Down' })
  const label = (typeof firstField === 'object' && firstField?.label) ? firstField.label : ''
  notify('已绑定数据集：' + d.name + (label ? ' · ' + label : ''))
}
</script>
