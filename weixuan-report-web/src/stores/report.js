/**
 * 报表设计器状态管理 (Pinia)
 * 管理报表数据、选中单元格、合并、行列操作、撤销重做
 * @author weixuan
 */
import { defineStore } from 'pinia'
import { createCellDef, createEmptyReport, normalizeReport, colIndexToName } from '../utils/reportModel'
import { api } from '../api'

export const useReportStore = defineStore('report', {
  state: () => ({
    report: createEmptyReport(),
    fileName: '',          // 当前报表文件（classpath:... 形式）
    currentProvider: '',   // 当前报表提供者前缀
    selected: null,        // 当前选中单元格 {row, col} (0-based)
    selection: null,       // 区域选择 {r1, c1, r2, c2} (0-based)
    merges: [],            // 合并单元格 [{row,col,rowspan,colspan}] (0-based)
    rowBands: {},          // 行 band 映射
    undoStack: [],
    redoStack: [],
    dirty: false,
    loading: false,
    message: null
  }),

  getters: {
    rowCount: (s) => s.report.rows.length,
    colCount: (s) => s.report.columns.length,
    selectedCell(state) {
      if (!state.selected) return null
      const { row, col } = state.selected
      return state.report.cellsMap[(row + 1) + ',' + (col + 1)] || null
    },
    cellDisplayName() {
      if (!this.selected) return ''
      return colIndexToName(this.selected.col) + (this.selected.row + 1)
    }
  },

  actions: {
    /** 快照当前状态用于撤销 */
    snapshot() {
      return JSON.stringify({
        report: this.report,
        merges: this.merges,
        rowBands: this.rowBands
      })
    },
    restore(snap) {
      const data = JSON.parse(snap)
      this.report = data.report
      this.merges = data.merges || []
      this.rowBands = data.rowBands || {}
    },
    commit() {
      this.undoStack.push(this._beforeSnap)
      if (this.undoStack.length > 100) this.undoStack.shift()
      this.redoStack = []
      this.dirty = true
      this._beforeSnap = null
    },
    beginChange() {
      this._beforeSnap = this.snapshot()
    },
    undo() {
      if (!this.undoStack.length) return
      this.redoStack.push(this.snapshot())
      this.restore(this.undoStack.pop())
      this.dirty = true
    },
    redo() {
      if (!this.redoStack.length) return
      this.undoStack.push(this.snapshot())
      this.restore(this.redoStack.pop())
      this.dirty = true
    },

    /** 加载报表 */
    async load(file) {
      this.loading = true
      try {
        const resp = await api.loadReport(file)
        this.report = normalizeReport(resp.data)
        this.fileName = file
        this.merges = []
        this.rowBands = {}
        for (const row of this.report.rows) {
          if (row.band) this.rowBands[row.rowNumber] = row.band
        }
        // 从 cell 的 rowSpan/colSpan 还原 merges
        for (const cell of Object.values(this.report.cellsMap)) {
          if ((cell.rowSpan || 0) > 1 || (cell.colSpan || 0) > 1) {
            this.merges.push({
              row: cell.rowNumber - 1,
              col: cell.columnNumber - 1,
              rowspan: cell.rowSpan || 1,
              colspan: cell.colSpan || 1
            })
          }
        }
        this.selected = null
        this.selection = null
        this.undoStack = []
        this.redoStack = []
        this.dirty = false
        await this.syncMetaDatasets()
        return true
      } finally {
        this.loading = false
      }
    },

    /** 新建报表 */
    newReport() {
      this.beginChange()
      this.report = createEmptyReport()
      this.fileName = ''
      this.merges = []
      this.rowBands = {}
      this.selected = null
      this.selection = null
      this.commit()
      this.syncMetaDatasets()
    },

    /**
     * 把「数据集管理」中定义的数据集同步进当前报表的 datasources，
     * 这样设计器能选到它们，且序列化后 XML 带完整定义（预览可出数）。
     * 报表自身已有的数据源优先保留。
     */
    async syncMetaDatasets() {
      try {
        const [dsResp, setResp] = await Promise.all([api.listDatasources(), api.listDatasets()])
        const metaSources = dsResp.data || []
        const metaSets = setResp.data || []
        if (!metaSets.length) return
        // 按数据源分组
        const bySource = {}
        for (const d of metaSets) {
          const key = d.datasourceId || '_none'
          ;(bySource[key] = bySource[key] || []).push(d)
        }
        const report = this.report
        report.datasources = report.datasources || []
        for (const [sourceId, sets] of Object.entries(bySource)) {
          const meta = metaSources.find((s) => s.id === sourceId)
          const metaType = meta?.type || 'jdbc'
          // 若报表已有同名数据源则合并其 datasets，否则新建
          let ds = report.datasources.find((x) => x.name === (meta?.name || 'ds'))
          if (!ds) {
            ds = {
              name: meta?.name || 'ds',
              type: metaType,
              driver: meta?.driver || '',
              url: meta?.url || '',
              username: meta?.username || '',
              password: meta?.password || '',
              beanId: meta?.bean || '',
              datasets: []
            }
            // API 数据源配置
            if (metaType === 'api') {
              ds.method = meta?.method || 'GET'
              ds.contentType = meta?.contentType || 'application/json'
              ds.jsonPath = meta?.jsonPath || ''
              ds.body = meta?.body || ''
              // headers 可能是数组或对象，统一成对象
              ds.headers = Array.isArray(meta?.headers)
                ? Object.fromEntries((meta.headers).filter((h) => h?.name).map((h) => [h.name, h.value || '']))
                : (meta?.headers || {})
            }
            report.datasources.push(ds)
          }
          ds.datasets = ds.datasets || []
          for (const s of sets) {
            // 避免重复
            if (ds.datasets.some((d) => d.name === s.name)) continue
            const dataset = {
              name: s.name,
              type: metaType === 'api' ? 'api' : (s.type || 'sql'),
              sql: s.sql || '',
              clazz: s.clazz || '',
              method: s.method || '',
              fields: (s.fields || []).map((f) => ({ name: typeof f === 'string' ? f : f.name })),
              parameters: s.parameters || []
            }
            // API 数据集可覆盖 URL 等
            if (metaType === 'api') {
              dataset.url = s.url || ''
              dataset.method = s.method || ''
              dataset.contentType = s.contentType || ''
              dataset.jsonPath = s.jsonPath || ''
              dataset.body = s.body || ''
              dataset.headers = Array.isArray(s.headers)
                ? Object.fromEntries((s.headers).filter((h) => h?.name).map((h) => [h.name, h.value || '']))
                : (s.headers || {})
            }
            ds.datasets.push(dataset)
          }
        }
      } catch (e) { /* 元数据加载失败不影响设计器基本功能 */ }
    },

    /** 选中单元格 */
    selectCell(row, col) {
      this.selected = { row, col }
      this.selection = null
    },
    selectRange(r1, c1, r2, c2) {
      this.selection = {
        r1: Math.min(r1, r2), c1: Math.min(c1, c2),
        r2: Math.max(r1, r2), c2: Math.max(c1, c2)
      }
      this.selected = { row: r1, col: c1 }
    },
    /** 全选所有单元格（Ctrl+A） */
    selectAll() {
      const maxR = Math.max(0, this.report.rows.length - 1)
      const maxC = Math.max(0, this.report.columns.length - 1)
      this.selection = { r1: 0, c1: 0, r2: maxR, c2: maxC }
      this.selected = { row: 0, col: 0 }
    },
    /** 当前操作涉及的单元格坐标列表 */
    targetCells() {
      if (this.selection) {
        const cells = []
        for (let r = this.selection.r1; r <= this.selection.r2; r++) {
          for (let c = this.selection.c1; c <= this.selection.c2; c++) cells.push({ row: r, col: c })
        }
        return cells
      }
      return this.selected ? [this.selected] : []
    },
    getCell(row, col) {
      return this.report.cellsMap[(row + 1) + ',' + (col + 1)]
    },
    ensureCell(row, col) {
      const key = (row + 1) + ',' + (col + 1)
      if (!this.report.cellsMap[key]) {
        this.report.cellsMap[key] = createCellDef(row + 1, col + 1)
      }
      return this.report.cellsMap[key]
    },

    /** 修改单元格属性（可作用于选中区域） */
    updateCell(patch, valuePatch = null) {
      const cells = this.targetCells()
      if (!cells.length) return
      this.beginChange()
      // 先拆分出 cellStyle，避免在循环中修改传入对象（否则第二个单元格拿不到样式）
      const stylePatch = patch?.cellStyle ? { ...patch.cellStyle } : null
      const restPatch = patch ? { ...patch } : null
      if (restPatch) delete restPatch.cellStyle
      for (const { row, col } of cells) {
        const cell = this.ensureCell(row, col)
        if (stylePatch) {
          cell.cellStyle = Object.assign({}, cell.cellStyle, stylePatch)
        }
        if (restPatch) {
          Object.assign(cell, restPatch)
        }
        if (valuePatch) {
          cell.value = Object.assign({}, cell.value, valuePatch)
        }
      }
      this.commit()
    },

    /** 设置单元格值（单格，支持直接编辑） */
    setCellValue(row, col, value) {
      this.beginChange()
      const cell = this.ensureCell(row, col)
      if (cell.value.type !== 'simple') {
        cell.value = { type: 'simple', value: '' }
      }
      cell.value.value = value
      this.commit()
    },

    /** 粘贴单元格（复制源单元格的完整定义到当前选中区域） */
    pasteCell(sourceCell) {
      const cells = this.targetCells()
      if (!cells.length || !sourceCell) return
      this.beginChange()
      for (const { row, col } of cells) {
        const cell = this.ensureCell(row, col)
        const copy = JSON.parse(JSON.stringify(sourceCell))
        copy.rowNumber = row + 1
        copy.columnNumber = col + 1
        copy.name = cell.name
        this.report.cellsMap[(row + 1) + ',' + (col + 1)] = copy
      }
      this.commit()
    },

    /** 修改当前单元格 value 对象的字段（类型/表达式/数据集属性等） */
    updateCellValueField(key, value) {
      if (!this.selected) return
      this.beginChange()
      const cell = this.ensureCell(this.selected.row, this.selected.col)
      cell.value = Object.assign({}, cell.value, { [key]: value })
      this.commit()
    },

    /** 切换当前单元格的值类型（含各类型默认字段） */
    changeCellValueType(type) {
      if (!this.selected) return
      this.beginChange()
      const cell = this.ensureCell(this.selected.row, this.selected.col)
      const defaults = {
        simple: { type: 'simple', value: '' },
        expression: { type: 'expression', value: '' },
        dataset: { type: 'dataset', datasetName: '', property: '', aggregate: 'group', conditions: [], order: 'none', mappingType: 'simple' },
        image: { type: 'image', source: 'text', value: '', width: 80, height: 60 },
        zxing: { type: 'zxing', source: 'text', category: 'qrcode', value: '', width: 80, height: 80 }
      }
      cell.value = Object.assign({}, defaults[type] || { type, value: '' })
      if (type === 'dataset') cell.expand = 'Down'
      this.commit()
    },

    /** 设置当前单元格某一边框 */
    setCellBorder(side, key, value) {
      if (!this.selected) return
      this.beginChange()
      const cell = this.ensureCell(this.selected.row, this.selected.col)
      if (!cell.cellStyle[side + 'Border']) {
        cell.cellStyle[side + 'Border'] = { width: 1, style: 'none', color: '0,0,0' }
      }
      cell.cellStyle[side + 'Border'][key] = value
      this.commit()
    },

    /** 为当前选中区域设置全部边框 */
    setAllBorders(style) {
      const border = style === 'none'
        ? { width: 0, style: 'none', color: '0,0,0' }
        : { width: 1, style: style, color: '0,0,0' }
      this.updateCell({ cellStyle: {
        leftBorder: Object.assign({}, border),
        rightBorder: Object.assign({}, border),
        topBorder: Object.assign({}, border),
        bottomBorder: Object.assign({}, border)
      } })
    },

    /**
     * Excel 风格边框预设
     * preset: none | all | outer | thick | bottom | top | left | right
     * 单边为 toggle：当前有线则清除，无线则添加
     */
    applyBorder(preset, color) {
      const c = color || '0,0,0'
      const line = (width) => ({ width, style: 'solid', color: c })
      const none = { width: 0, style: 'none', color: c }
      let patch = null
      if (preset === 'none') {
        patch = { leftBorder: { ...none }, rightBorder: { ...none }, topBorder: { ...none }, bottomBorder: { ...none } }
      } else if (preset === 'outer' && this.selection) {
        // 框选区域时，只给区域最外圈单元格画对应的外侧边
        const sel = this.selection
        this.beginChange()
        for (let r = sel.r1; r <= sel.r2; r++) {
          for (let c = sel.c1; c <= sel.c2; c++) {
            const cell = this.ensureCell(r, c)
            const p = {}
            if (r === sel.r1) p.topBorder = line(1)
            if (r === sel.r2) p.bottomBorder = line(1)
            if (c === sel.c1) p.leftBorder = line(1)
            if (c === sel.c2) p.rightBorder = line(1)
            cell.cellStyle = Object.assign({}, cell.cellStyle, p)
          }
        }
        this.commit()
        return
      } else if (preset === 'all' || preset === 'outer') {
        patch = { leftBorder: line(1), rightBorder: line(1), topBorder: line(1), bottomBorder: line(1) }
      } else if (preset === 'thick') {
        patch = { leftBorder: line(3), rightBorder: line(3), topBorder: line(3), bottomBorder: line(3) }
      } else if (['bottom', 'top', 'left', 'right'].includes(preset)) {
        const cur = this.selectedCell?.cellStyle?.[preset + 'Border']
        const has = cur && cur.style !== 'none' && (cur.width || 0) > 0
        patch = { [preset + 'Border']: has ? { ...none } : line(1) }
      }
      if (patch) this.updateCell({ cellStyle: patch })
    },

    /** 将数据集字段绑定到指定单元格（拖拽场景） */
    bindFieldToCell(row, col, payload) {
      this.beginChange()
      const cell = this.ensureCell(row, col)
      cell.value = {
        type: 'dataset',
        datasetName: payload.datasetName || '',
        property: payload.property || '',
        aggregate: 'select',
        conditions: [],
        order: 'none',
        mappingType: 'simple'
      }
      cell.expand = 'Down'
      cell.cellStyle = Object.assign({}, cell.cellStyle, { format: payload.format || '' })
      this.selected = { row, col }
      this.commit()
    },

    /** 全表框线：给所有已存在单元格的四边加细框 */
    applyBorderToAll(color) {
      const c = color || '0,0,0'
      const line = { width: 1, style: 'solid', color: c }
      this.beginChange()
      for (const cell of Object.values(this.report.cellsMap || {})) {
        cell.cellStyle = Object.assign({}, cell.cellStyle, {
          leftBorder: { ...line }, rightBorder: { ...line },
          topBorder: { ...line }, bottomBorder: { ...line }
        })
      }
      this.commit()
    },

    // ============ 行列操作 ============
    insertRow(atIndex, count = 1, below = false) {
      this.beginChange()
      const pos = below ? atIndex + 1 : atIndex
      // 从后往前插入行定义
      for (let i = 0; i < count; i++) {
        this.report.rows.splice(pos + i, 0, { rowNumber: 0, height: 18, band: null })
      }
      this.renumberRows()
      this.shiftCells('row', pos, count, 1)
      this.shiftMerges('row', pos, count, 1)
      this.commit()
    },
    deleteRow(atIndex, count = 1) {
      if (this.report.rows.length <= count) return
      this.beginChange()
      this.report.rows.splice(atIndex, count)
      this.renumberRows()
      this.shiftCells('row', atIndex, count, -1)
      this.shiftMerges('row', atIndex, count, -1)
      this.commit()
    },
    insertCol(atIndex, count = 1, right = false) {
      this.beginChange()
      const pos = right ? atIndex + 1 : atIndex
      for (let i = 0; i < count; i++) {
        this.report.columns.splice(pos + i, 0, { columnNumber: 0, width: 80, hide: false })
      }
      this.renumberCols()
      this.shiftCells('col', pos, count, 1)
      this.shiftMerges('col', pos, count, 1)
      this.commit()
    },
    deleteCol(atIndex, count = 1) {
      if (this.report.columns.length <= count) return
      this.beginChange()
      this.report.columns.splice(atIndex, count)
      this.renumberCols()
      this.shiftCells('col', atIndex, count, -1)
      this.shiftMerges('col', atIndex, count, -1)
      this.commit()
    },
    renumberRows() {
      this.report.rows.forEach((r, i) => { r.rowNumber = i + 1 })
    },
    renumberCols() {
      this.report.columns.forEach((c, i) => { c.columnNumber = i + 1 })
    },
    /** 移动/删除 cellsMap 中某维度的单元格 */
    shiftCells(dim, index, count, direction) {
      const newMap = {}
      for (const cell of Object.values(this.report.cellsMap)) {
        let r = cell.rowNumber - 1
        let c = cell.columnNumber - 1
        const pos = dim === 'row' ? r : c
        if (direction > 0) {
          if (pos >= index) {
            if (dim === 'row') r += count; else c += count
          }
        } else {
          if (pos >= index && pos < index + count) continue // 删除
          if (pos >= index + count) {
            if (dim === 'row') r -= count; else c -= count
          }
        }
        const nc = createCellDef(r + 1, c + 1)
        // 保留原属性
        nc.value = cell.value
        nc.cellStyle = cell.cellStyle
        nc.expand = cell.expand
        nc.leftParentCellName = cell.leftParentCellName
        nc.topParentCellName = cell.topParentCellName
        nc.fillBlankRows = cell.fillBlankRows
        nc.multiple = cell.multiple
        nc.linkUrl = cell.linkUrl
        nc.linkTargetWindow = cell.linkTargetWindow
        nc.linkParameters = cell.linkParameters
        nc.conditionPropertyItems = cell.conditionPropertyItems
        newMap[(r + 1) + ',' + (c + 1)] = nc
      }
      // 补齐范围内不存在的格子
      for (let r = 0; r < this.report.rows.length; r++) {
        for (let c = 0; c < this.report.columns.length; c++) {
          if (!newMap[(r + 1) + ',' + (c + 1)]) {
            newMap[(r + 1) + ',' + (c + 1)] = createCellDef(r + 1, c + 1)
          }
        }
      }
      this.report.cellsMap = newMap
    },
    shiftMerges(dim, index, count, direction) {
      const newMerges = []
      for (const m of this.merges) {
        const pos = dim === 'row' ? m.row : m.col
        let r = m.row, c = m.col
        let rowspan = m.rowspan, colspan = m.colspan
        if (direction > 0) {
          if (pos >= index) {
            if (dim === 'row') r += count; else c += count
          }
        } else {
          if (pos >= index && pos < index + count) continue
          if (pos >= index + count) {
            if (dim === 'row') r -= count; else c -= count
          }
        }
        // 缩小跨越被删行列的 merge
        if (direction < 0 && dim === 'row') {
          const deletedEnd = index + count - 1
          if (r <= index && r + rowspan - 1 >= index) {
            rowspan = Math.max(1, rowspan - Math.min(rowspan - 1, deletedEnd - index + 1))
          }
        }
        if (direction < 0 && dim === 'col') {
          const deletedEnd = index + count - 1
          if (c <= index && c + colspan - 1 >= index) {
            colspan = Math.max(1, colspan - Math.min(colspan - 1, deletedEnd - index + 1))
          }
        }
        if (rowspan > 1 || colspan > 1) newMerges.push({ row: r, col: c, rowspan, colspan })
      }
      this.merges = newMerges
    },
    setRowHeight(rowIndex, height) {
      this.beginChange()
      this.report.rows[rowIndex].height = height
      this.commit()
    },
    setColWidth(colIndex, width) {
      this.beginChange()
      this.report.columns[colIndex].width = width
      this.commit()
    },
    setRowBand(rowIndex, band) {
      this.beginChange()
      const rowNumber = rowIndex + 1
      if (band) this.rowBands[rowNumber] = band
      else delete this.rowBands[rowNumber]
      this.report.rows[rowIndex].band = band || null
      this.commit()
    },

    // ============ 合并 ============
    isMerged(row, col) {
      return this.merges.some((m) =>
        row >= m.row && row < m.row + m.rowspan && col >= m.col && col < m.col + m.colspan
      )
    },
    isMergeStart(row, col) {
      return this.merges.some((m) => m.row === row && m.col === col)
    },
    getMergeAt(row, col) {
      return this.merges.find((m) =>
        row >= m.row && row < m.row + m.rowspan && col >= m.col && col < m.col + m.colspan
      )
    },
    mergeSelection() {
      if (!this.selection) {
        this.setMessage('请先框选一个区域')
        return
      }
      const { r1, c1, r2, c2 } = this.selection
      if (r1 === r2 && c1 === c2) {
        this.setMessage('请选择多个单元格')
        return
      }
      this.beginChange()
      // 移除与选中区域重叠的旧 merge
      this.merges = this.merges.filter((m) =>
        !(m.row < r2 + 1 && m.row + m.rowspan > r1 && m.col < c2 + 1 && m.col + m.colspan > c1)
      )
      this.merges.push({ row: r1, col: c1, rowspan: r2 - r1 + 1, colspan: c2 - c1 + 1 })
      this.commit()
      this.selection = null
    },
    unmergeSelection() {
      const cells = this.selection ? this.targetCells() : (this.selected ? [this.selected] : [])
      if (!cells.length) return
      this.beginChange()
      for (const { row, col } of cells) {
        const m = this.getMergeAt(row, col)
        if (m) this.merges = this.merges.filter((x) => x !== m)
      }
      this.commit()
    },

    // ============ 保存 ============
    async save(file, xml) {
      await api.saveReportFile(file, xml)
      this.dirty = false
      this.fileName = file
    },

    setMessage(msg) {
      this.message = msg
      setTimeout(() => { if (this.message === msg) this.message = null }, 3000)
    }
  }
})
