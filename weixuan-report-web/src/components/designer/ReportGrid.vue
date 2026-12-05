<template>
  <div class="report-grid" ref="gridRef" tabindex="-1" @keydown.tab="onGridTab">
    <div class="grid-scroll">
      <table class="grid-table" :style="{ width: totalWidth + 'px' }">
        <thead>
          <tr>
            <th class="corner-cell" :style="{ width: headerWidth + 'px' }"></th>
            <th
              v-for="(col, c) in store.colCount"
              :key="'ch' + c"
              class="col-header"
              :class="{ 'header-active': isColInSelection(c) }"
              :style="{ width: colWidth(c) + 'px' }"
              @mousedown="onColHeaderMouseDown($event, c)"
              @contextmenu="onHeaderContextMenu($event, 'col', c)"
            >
              {{ colName(c) }}
              <span class="col-resize" @mousedown.stop="onColResizeStart($event, c)"></span>
            </th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(row, r) in store.rowCount" :key="'r' + r">
            <th
              class="row-header"
              :class="{ 'header-active': isRowInSelection(r) }"
              :style="{ height: rowHeight(r) + 'px' }"
              @mousedown="onRowHeaderMouseDown($event, r)"
              @contextmenu="onHeaderContextMenu($event, 'row', r)"
            >
              {{ r + 1 }}
              <span class="row-resize" @mousedown.stop="onRowResizeStart($event, r)"></span>
            </th>
            <template v-for="(col, c) in store.colCount" :key="'c' + r + '-' + c">
              <!-- 被合并覆盖的格子跳过渲染 -->
              <td
                v-if="!isCovered(r, c)"
                class="grid-cell"
                :class="{
                  selected: isSelected(r, c),
                  'range-selected': isInRange(r, c),
                  editing: editing && editing.row === r && editing.col === c,
                  'drop-target': dragOverCell === r + ',' + c
                }"
                :data-r="r"
                :data-c="c"
                :rowspan="mergeSpan(r, c).rowspan"
                :colspan="mergeSpan(r, c).colspan"
                :style="cellStyle(r, c)"
                @mousedown="onCellMouseDown($event, r, c)"
                @dblclick="onCellDblClick($event, r, c)"
                @contextmenu="onCellContextMenu($event, r, c)"
                @dragover="onCellDragOver($event, r, c)"
                @dragleave="dragOverCell = null"
                @drop="onCellDrop($event, r, c)"
              >
                <template v-if="editing && editing.row === r && editing.col === c">
                  <input
                    ref="editInput"
                    v-model="editing.text"
                    class="cell-editor"
                    @keydown.enter.prevent="commitEdit"
                    @keydown.tab.stop.prevent="onEditorTab($event)"
                    @keydown.esc.prevent="cancelEdit"
                    @blur="commitEdit"
                  />
                </template>
                <template v-else>
                  <span class="cell-content" v-html="displayValue(r, c)"></span>
                  <span v-if="cellExpand(r, c) !== 'None'" class="expand-badge" :class="'expand-' + cellExpand(r, c)">
                    {{ cellExpand(r, c) === 'Right' ? '→' : cellExpand(r, c) === 'Down' ? '↓' : '' }}
                  </span>
                </template>
              </td>
            </template>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- 右键菜单 -->
    <div v-if="contextMenu.show" class="context-menu" :style="{ left: contextMenu.x + 'px', top: contextMenu.y + 'px' }">
      <template v-if="contextMenu.type === 'cell'">
        <div class="ctx-item" @click="ctxAction('merge')">合并单元格</div>
        <div class="ctx-item" @click="ctxAction('unmerge')">拆分单元格</div>
        <div class="ctx-sep"></div>
        <div class="ctx-item" @click="ctxAction('insertRowAbove')">在上方插入行</div>
        <div class="ctx-item" @click="ctxAction('insertRowBelow')">在下方插入行</div>
        <div class="ctx-item" @click="ctxAction('insertColLeft')">在左侧插入列</div>
        <div class="ctx-item" @click="ctxAction('insertColRight')">在右侧插入列</div>
        <div class="ctx-sep"></div>
        <div class="ctx-item danger" @click="ctxAction('deleteRow')">删除行</div>
        <div class="ctx-item danger" @click="ctxAction('deleteCol')">删除列</div>
        <div class="ctx-sep"></div>
        <div class="ctx-item" @click="ctxAction('clearContent')">清除内容</div>
        <div class="ctx-item" @click="ctxAction('rowHeight')">设置行高…</div>
        <div class="ctx-item" @click="ctxAction('colWidth')">设置列宽…</div>
      </template>
      <template v-else-if="contextMenu.type === 'row'">
        <div class="ctx-item" @click="ctxAction('insertRowAbove')">在上方插入行</div>
        <div class="ctx-item" @click="ctxAction('insertRowBelow')">在下方插入行</div>
        <div class="ctx-sep"></div>
        <div class="ctx-item" @click="ctxAction('setBandTitle')">设为标题行</div>
        <div class="ctx-item" @click="ctxAction('setBandHeader')">设为重复表头</div>
        <div class="ctx-item" @click="ctxAction('setBandFooter')">设为重复表尾</div>
        <div class="ctx-item" @click="ctxAction('setBandSummary')">设为汇总行</div>
        <div class="ctx-item" @click="ctxAction('clearBand')">取消行类型</div>
        <div class="ctx-sep"></div>
        <div class="ctx-item danger" @click="ctxAction('deleteRow')">删除行</div>
        <div class="ctx-item" @click="ctxAction('rowHeight')">设置行高…</div>
      </template>
      <template v-else-if="contextMenu.type === 'col'">
        <div class="ctx-item" @click="ctxAction('insertColLeft')">在左侧插入列</div>
        <div class="ctx-item" @click="ctxAction('insertColRight')">在右侧插入列</div>
        <div class="ctx-sep"></div>
        <div class="ctx-item danger" @click="ctxAction('deleteCol')">删除列</div>
        <div class="ctx-item" @click="ctxAction('colWidth')">设置列宽…</div>
      </template>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, nextTick, onMounted, onUnmounted } from 'vue'
import { useReportStore } from '../../stores/report'
import { colIndexToName, rgbToCss } from '../../utils/reportModel'

const store = useReportStore()
const emit = defineEmits(['prompt-size', 'field-drop'])
// 拖拽字段到单元格
const dragOverCell = ref(null)
function onCellDragOver(e, r, c) {
  if (![...(e.dataTransfer?.types || [])].includes('application/x-report-field')) return
  e.preventDefault()
  e.dataTransfer.dropEffect = 'copy'
  dragOverCell.value = r + ',' + c
}
function onCellDrop(e, r, c) {
  dragOverCell.value = null
  const raw = e.dataTransfer?.getData('application/x-report-field')
  if (!raw) return
  e.preventDefault()
  try { emit('field-drop', JSON.parse(raw), r, c) } catch (err) { /* ignore */ }
}

const headerWidth = 44
const gridRef = ref(null)
const editInput = ref(null)
const editing = ref(null) // {row, col, text}

const totalWidth = computed(() => headerWidth + store.report.columns.reduce((sum, c) => sum + (c.width || 80), 0))

const colName = (c) => colIndexToName(c)
const colWidth = (c) => store.report.columns[c]?.width || 80
const rowHeight = (r) => store.report.rows[r]?.height || 18

const isSelected = (r, c) => store.selected?.row === r && store.selected?.col === c
const isColInSelection = (c) => store.selection ? (c >= store.selection.c1 && c <= store.selection.c2) : store.selected?.col === c
const isRowInSelection = (r) => store.selection ? (r >= store.selection.r1 && r <= store.selection.r2) : store.selected?.row === r
const isInRange = (r, c) => store.selection && r >= store.selection.r1 && r <= store.selection.r2 && c >= store.selection.c1 && c <= store.selection.c2

const isCovered = (r, c) => {
  const m = store.getMergeAt(r, c)
  return !!(m && !(m.row === r && m.col === c))
}
const mergeSpan = (r, c) => {
  const m = store.getMergeAt(r, c)
  return m && m.row === r && m.col === c ? { rowspan: m.rowspan, colspan: m.colspan } : { rowspan: 1, colspan: 1 }
}
const cellExpand = (r, c) => store.getCell(r, c)?.expand || 'None'

const cellStyle = (r, c) => {
  const cell = store.getCell(r, c)
  if (!cell) return {}
  const s = cell.cellStyle || {}
  const style = {
    fontSize: (s.fontSize || 9) + 'pt',
    fontFamily: s.fontFamily && s.fontFamily !== '0' ? s.fontFamily : 'inherit',
    color: rgbToCss(s.forecolor),
    textAlign: s.align === 'center' ? 'center' : s.align === 'right' ? 'right' : 'left',
    verticalAlign: s.valign === 'middle' ? 'middle' : s.valign === 'bottom' ? 'bottom' : 'top',
    fontWeight: s.bold ? 'bold' : 'normal',
    fontStyle: s.italic ? 'italic' : 'normal',
    textDecoration: s.underline ? 'underline' : 'none'
  }
  if (s.bgcolor) style.backgroundColor = rgbToCss(s.bgcolor)
  // 注意：不能用 style.cssText 覆盖，否则会清掉上面已设置的背景色/字号/对齐等内联样式
  const borderCss = (b) => `${b.width || 1}px ${b.style || 'solid'} ${rgbToCss(b.color)}`
  if (s.leftBorder && s.leftBorder.style !== 'none' && s.leftBorder.width !== 0) style.borderLeft = borderCss(s.leftBorder)
  if (s.rightBorder && s.rightBorder.style !== 'none' && s.rightBorder.width !== 0) style.borderRight = borderCss(s.rightBorder)
  if (s.topBorder && s.topBorder.style !== 'none' && s.topBorder.width !== 0) style.borderTop = borderCss(s.topBorder)
  if (s.bottomBorder && s.bottomBorder.style !== 'none' && s.bottomBorder.width !== 0) style.borderBottom = borderCss(s.bottomBorder)
  return style
}

const displayValue = (r, c) => {
  const cell = store.getCell(r, c)
  if (!cell || !cell.value) return ''
  const v = cell.value
  if (v.type === 'image') {
    return `<span class="cell-placeholder">🖼 图片</span>`
  }
  if (v.type === 'chart') return `<span class="cell-placeholder">📊 图表</span>`
  if (v.type === 'zxing') return `<span class="cell-placeholder">▦ ${v.category === 'barcode' ? '条码' : '二维码'}</span>`
  if (v.type === 'dataset') {
    return `<span class="cell-dataset">${escapeHtml(v.datasetName || '')}.${escapeHtml(v.property || '')}</span>`
  }
  return escapeHtml(v.value || '')
}
const escapeHtml = (s) => String(s).replace(/[&<>"']/g, (m) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]))

// ============ 鼠标选择 ============
let dragging = false
let dragStart = null

const onCellMouseDown = (e, r, c) => {
  if (e.button === 2) return
  e.preventDefault()
  gridRef.value?.focus({ preventScroll: true })
  dragging = true
  dragStart = { r, c }
  if (e.shiftKey && store.selected) {
    store.selectRange(store.selected.row, store.selected.col, r, c)
  } else {
    store.selectCell(r, c)
  }
}
const onRowHeaderMouseDown = (e, r) => {
  e.preventDefault()
  store.selectRange(r, 0, r, store.colCount - 1)
}
const onColHeaderMouseDown = (e, c) => {
  e.preventDefault()
  store.selectRange(0, c, store.rowCount - 1, c)
}
const onMouseMove = (e) => {
  if (!dragging || !dragStart) return
  const cellInfo = cellFromPoint(e.clientX, e.clientY)
  if (cellInfo) {
    store.selectRange(dragStart.r, dragStart.c, cellInfo.r, cellInfo.c)
  }
}
const onMouseUp = () => {
  dragging = false
  dragStart = null
}
const cellFromPoint = (x, y) => {
  // 通过元素查找
  let el = document.elementFromPoint(x, y)
  while (el && !el.classList?.contains('grid-cell')) el = el.parentElement
  if (el && el.dataset.r !== undefined) {
    return { r: parseInt(el.dataset.r), c: parseInt(el.dataset.c) }
  }
  return null
}

// ============ 编辑 ============
const onCellDblClick = (e, r, c) => {
  const cell = store.getCell(r, c)
  if (!cell) return
  if (cell.value.type !== 'simple') {
    store.selectCell(r, c)
    emit('prompt-size', 'property')
    return
  }
  store.selectCell(r, c)
  editing.value = { row: r, col: c, text: cell.value.value || '' }
  nextTick(() => { editInput.value?.focus(); editInput.value?.select() })
}
const commitEdit = () => {
  if (!editing.value) return
  store.setCellValue(editing.value.row, editing.value.col, editing.value.text)
  editing.value = null
}
const cancelEdit = () => { editing.value = null }

// ============ Tab 键切换单元格 ============
/** 按 Tab 顺序移动选中单元格（跳过被合并覆盖的格子，首尾循环） */
const moveSelection = (offset) => {
  if (!store.selected) { store.selectCell(0, 0); return }
  const maxR = store.rowCount - 1
  const maxC = store.colCount - 1
  const total = (maxR + 1) * (maxC + 1)
  let idx = store.selected.row * (maxC + 1) + store.selected.col
  let r = store.selected.row
  let c = store.selected.col
  for (let i = 0; i < total; i++) {
    idx = (idx + offset + total) % total
    r = Math.floor(idx / (maxC + 1))
    c = idx % (maxC + 1)
    if (!isCovered(r, c)) break
  }
  store.selectCell(r, c)
  nextTick(() => {
    gridRef.value?.querySelector(`td[data-r="${r}"][data-c="${c}"]`)
      ?.scrollIntoView({ block: 'nearest', inline: 'nearest' })
  })
}
const onEditorTab = (e) => {
  const offset = e.shiftKey ? -1 : 1
  commitEdit()
  nextTick(() => moveSelection(offset))
}
const onGridTab = (e) => {
  if (editing.value || !store.selected) return
  e.preventDefault()
  moveSelection(e.shiftKey ? -1 : 1)
}

// ============ 右键菜单 ============
const contextMenu = ref({ show: false, x: 0, y: 0, type: 'cell', row: 0, col: 0 })
const onCellContextMenu = (e, r, c) => {
  e.preventDefault()
  if (!store.isSelected(r, c)) store.selectCell(r, c)
  openContextMenu(e, 'cell', r, c)
}
const onHeaderContextMenu = (e, type, idx) => {
  e.preventDefault()
  openContextMenu(e, type, type === 'row' ? idx : 0, type === 'col' ? idx : 0)
}
const openContextMenu = (e, type, row, col) => {
  const rect = gridRef.value.getBoundingClientRect()
  contextMenu.value = {
    show: true,
    x: e.clientX - rect.left,
    y: e.clientY - rect.top,
    type, row, col
  }
}
const closeContextMenu = () => { contextMenu.value.show = false }

const ctxAction = (action) => {
  const { type, row, col } = contextMenu.value
  closeContextMenu()
  switch (action) {
    case 'merge': store.mergeSelection(); break
    case 'unmerge': store.unmergeSelection(); break
    case 'insertRowAbove': store.insertRow(type === 'row' ? row : (store.selected?.row ?? row), 1, false); break
    case 'insertRowBelow': store.insertRow(type === 'row' ? row : (store.selected?.row ?? row), 1, true); break
    case 'insertColLeft': store.insertCol(type === 'col' ? col : (store.selected?.col ?? col), 1, false); break
    case 'insertColRight': store.insertCol(type === 'col' ? col : (store.selected?.col ?? col), 1, true); break
    case 'deleteRow': store.deleteRow(type === 'row' ? row : (store.selected?.row ?? row), 1); break
    case 'deleteCol': store.deleteCol(type === 'col' ? col : (store.selected?.col ?? col), 1); break
    case 'clearContent': store.updateCell(null, { type: 'simple', value: '' }); break
    case 'setBandTitle': store.setRowBand(row, 'title'); break
    case 'setBandHeader': store.setRowBand(row, 'headerrepeat'); break
    case 'setBandFooter': store.setRowBand(row, 'footerrepeat'); break
    case 'setBandSummary': store.setRowBand(row, 'summary'); break
    case 'clearBand': store.setRowBand(row, null); break
    case 'rowHeight': emit('prompt-size', 'row', store.selected?.row ?? row); break
    case 'colWidth': emit('prompt-size', 'col', store.selected?.col ?? col); break
  }
}

// ============ 拖拽调整行列尺寸 ============
let resizing = null
const onColResizeStart = (e, c) => {
  e.preventDefault()
  resizing = { type: 'col', index: c, startX: e.clientX, startVal: colWidth(c) }
}
const onRowResizeStart = (e, r) => {
  e.preventDefault()
  resizing = { type: 'row', index: r, startY: e.clientY, startVal: rowHeight(r) }
}
const onResizeMove = (e) => {
  if (!resizing) return
  if (resizing.type === 'col') {
    const delta = e.clientX - resizing.startX
    const val = Math.max(20, resizing.startVal + delta)
    store.report.columns[resizing.index].width = val
  } else {
    const delta = e.clientY - resizing.startY
    const val = Math.max(12, resizing.startVal + delta)
    store.report.rows[resizing.index].height = val
  }
}
const onResizeEnd = () => {
  if (resizing) {
    store.dirty = true
    resizing = null
  }
}

onMounted(() => {
  document.addEventListener('mousemove', onMouseMove)
  document.addEventListener('mouseup', onMouseUp)
  document.addEventListener('mousemove', onResizeMove)
  document.addEventListener('mouseup', onResizeEnd)
  document.addEventListener('click', closeContextMenu)
})
onUnmounted(() => {
  document.removeEventListener('mousemove', onMouseMove)
  document.removeEventListener('mouseup', onMouseUp)
  document.removeEventListener('mousemove', onResizeMove)
  document.removeEventListener('mouseup', onResizeEnd)
  document.removeEventListener('click', closeContextMenu)
})

</script>
