/**
 * 报表数据模型工具
 * 完全对齐 WeixuanReport 后端 ReportDefinition 的 JSON 结构
 * @author weixuan
 */

/** point -> pixel (后端用 point, UI 用 pixel) */
export function pointToPixel(point) {
  return Math.round((point || 0) * 1.33333)
}

/** pixel -> point */
export function pixelToPoint(pixel) {
  return Math.round((pixel || 0) * 0.75)
}

/** mm -> point */
export function mmToPoint(mm) {
  return Math.round((mm || 0) * 2.834646)
}

/** 列索引转 Excel 列名: 0->A, 25->Z, 26->AA */
export function colIndexToName(index) {
  let name = ''
  let n = index + 1
  while (n > 0) {
    const rem = (n - 1) % 26
    name = String.fromCharCode(65 + rem) + name
    n = Math.floor((n - 1) / 26)
  }
  return name
}

/** 生成单元格名称: row/col 为 1-based */
export function cellName(rowNumber, columnNumber) {
  return colIndexToName(columnNumber - 1) + rowNumber
}

/** 创建一个默认单元格定义 */
export function createCellDef(rowNumber, columnNumber) {
  return {
    rowNumber,
    columnNumber,
    rowSpan: 0,
    colSpan: 0,
    name: cellName(rowNumber, columnNumber),
    expand: 'None',
    fillBlankRows: false,
    multiple: 0,
    cellStyle: {
      fontSize: 9,
      forecolor: '0,0,0',
      fontFamily: '宋体',
      align: 'center',
      valign: 'middle'
    },
    value: { type: 'simple', value: '' }
  }
}

/** 默认纸张设置 */
export function createPaper() {
  return {
    leftMargin: 90, rightMargin: 90, topMargin: 72, bottomMargin: 72,
    paperType: 'A4', pagingMode: 'fitpage', fixRows: 0,
    width: 595, height: 842, orientation: 'portrait',
    htmlReportAlign: 'left', bgImage: '',
    columnEnabled: false, columnCount: 2, columnMargin: 5,
    htmlIntervalRefreshValue: 0
  }
}

/** 创建一个全新的空报表 */
export function createEmptyReport(rowCount = 10, colCount = 11) {
  const rows = []
  const columns = []
  const cellsMap = {}
  for (let r = 1; r <= rowCount; r++) {
    rows.push({ rowNumber: r, height: 18, band: null })
    for (let c = 1; c <= colCount; c++) {
      cellsMap[r + ',' + c] = createCellDef(r, c)
    }
  }
  for (let c = 1; c <= colCount; c++) {
    columns.push({ columnNumber: c, width: 80, hide: false })
  }
  return {
    paper: createPaper(),
    rows,
    columns,
    datasources: [],
    cellsMap,
    searchFormXml: ''
  }
}

/** 颜色 "r,g,b" <-> css */
export function rgbToCss(rgb) {
  if (!rgb) return '#000000'
  if (rgb.startsWith('#')) return rgb
  const parts = String(rgb).split(',').map((v) => parseInt(v, 10))
  if (parts.length >= 3 && parts.every((n) => !isNaN(n))) {
    return '#' + parts.slice(0, 3).map((n) => ('0' + n.toString(16)).slice(-2)).join('')
  }
  return '#000000'
}

export function cssToRgb(css) {
  if (!css) return '0,0,0'
  if (css.startsWith('#')) {
    let hex = css.slice(1)
    if (hex.length === 3) hex = hex.split('').map((c) => c + c).join('')
    const r = parseInt(hex.slice(0, 2), 16)
    const g = parseInt(hex.slice(2, 4), 16)
    const b = parseInt(hex.slice(4, 6), 16)
    return `${r},${g},${b}`
  }
  return css
}

/** 从加载的报表 JSON 规整数据（补齐缺省字段），返回纯数据 */
export function normalizeReport(raw) {
  const report = raw || {}
  report.paper = Object.assign(createPaper(), report.paper || {})
  report.rows = report.rows || []
  report.columns = report.columns || []
  report.datasources = report.datasources || []
  report.cellsMap = report.cellsMap || {}
  report.header = report.header || null
  report.footer = report.footer || null
  report.searchFormXml = report.searchFormXml || ''
  // 补齐每个单元格缺省字段
  for (const key of Object.keys(report.cellsMap)) {
    const cell = report.cellsMap[key]
    cell.expand = cell.expand || 'None'
    cell.value = cell.value || { type: 'simple', value: '' }
    cell.cellStyle = Object.assign(
      { fontSize: 9, forecolor: '0,0,0', fontFamily: '宋体', align: 'center', valign: 'middle' },
      cell.cellStyle || {}
    )
    cell.name = cell.name || cellName(cell.rowNumber, cell.columnNumber)
  }
  return report
}
