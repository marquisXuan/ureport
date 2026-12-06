/**
 * 报表序列化器: Report JSON -> WeixuanReport XML
 * 精确移植原 WeixuanReport 前端 Utils.js:tableToXml，保证与后端 Parser 契约一致
 * @author weixuan
 */

/** XML 属性转义 */
function encode(text) {
  return String(text == null ? '' : text).replace(/[<>&"]/g, function (c) {
    return { '<': '&lt;', '>': '&gt;', '&': '&amp;', '"': '&quot;' }[c]
  })
}

/** 字段序列化（支持中文名/类型/字典/格式化/可见性/排序） */
function buildField(field, index) {
  const f = (typeof field === 'string') ? { name: field } : (field || {})
  let xml = `<field name="${encode(f.name)}"`
  if (f.label) xml += ` label="${encode(f.label)}"`
  if (f.type) xml += ` type="${encode(f.type)}"`
  if (f.dict) xml += ` dict="${encode(f.dict)}"`
  if (f.format) xml += ` format="${encode(f.format)}"`
  if (f.visible === false) xml += ` visible="false"`
  if (index !== undefined && index !== null) xml += ` order="${index + 1}"`
  return xml + '/>'
}

/** 条件序列化 */
function buildConditions(conditions) {
  let xml = ''
  if (!conditions) return xml
  const size = conditions.length
  for (const condition of conditions) {
    if (!condition.type || condition.type === 'property') {
      if (condition.left) {
        xml += `<condition property="${encode(condition.left)}" op="${encode(condition.operation)}" id="${condition.id}"`
      } else {
        xml += `<condition op="${encode(condition.operation)}" id="${condition.id}"`
      }
      xml += ` type="${condition.type || ''}"`
      xml += condition.join && size > 1 ? ` join="${condition.join}">` : '>'
      xml += `<value><![CDATA[${condition.right == null ? '' : condition.right}]]></value>`
    } else {
      xml += `<condition type="${condition.type}" op="${encode(condition.operation)}" id="${condition.id}"`
      xml += condition.join && size > 1 ? ` join="${condition.join}">` : '>'
      xml += `<left><![CDATA[${condition.left == null ? '' : condition.left}]]></left>`
      xml += `<right><![CDATA[${condition.right == null ? '' : condition.right}]]></right>`
    }
    xml += `</condition>`
  }
  return xml
}

/** 单元格样式序列化 */
function buildCellStyle(style, condition) {
  let xml = '<cell-style'
  if (condition) xml += ' for-condition="true"'
  const s = style || {}
  if (s.fontSize && s.fontSize !== '') xml += ` font-size="${s.fontSize}"`
  if (s.fontSizeScope) xml += ` font-size-scope="${s.fontSizeScope}"`
  if (s.forecolor && s.forecolor !== '') xml += ` forecolor="${s.forecolor}"`
  if (s.forecolorScope) xml += ` forecolor-scope="${s.forecolorScope}"`
  if (s.fontFamily) xml += ` font-family="${s.fontFamily === '0' ? '' : encode(s.fontFamily)}"`
  if (s.fontFamilyScope) xml += ` font-family-scope="${s.fontFamilyScope}"`
  if (s.bgcolor && s.bgcolor !== '') xml += ` bgcolor="${s.bgcolor}"`
  if (s.bgcolorScope) xml += ` bgcolor-scope="${s.bgcolorScope}"`
  if (s.format && s.format !== '') xml += ` format="${encode(s.format)}"`
  if (s.bold !== undefined && s.bold !== null) xml += ` bold="${s.bold}"`
  if (s.boldScope) xml += ` bold-scope="${s.boldScope}"`
  if (s.italic !== undefined && s.italic !== null) xml += ` italic="${s.italic}"`
  if (s.italicScope) xml += ` italic-scope="${s.italicScope}"`
  if (s.underline !== undefined && s.underline !== null) xml += ` underline="${s.underline}"`
  if (s.underlineScope) xml += ` underline-scope="${s.underlineScope}"`
  if (s.wrapCompute !== undefined && s.wrapCompute !== null) xml += ` wrap-compute="${s.wrapCompute}"`
  if (s.align && s.align !== '') xml += ` align="${s.align}"`
  if (s.alignScope) xml += ` align-scope="${s.alignScope}"`
  if (s.valign && s.valign !== '') xml += ` valign="${s.valign}"`
  if (s.valignScope) xml += ` valign-scope="${s.valignScope}"`
  if (s.lineHeight) xml += ` line-height="${s.lineHeight}"`
  xml += '>'
  for (const side of ['left', 'right', 'top', 'bottom']) {
    const border = s[side + 'Border']
    if (border && border.style !== 'none') {
      xml += `<${side}-border width="${border.width || 1}" style="${border.style}" color="${border.color || '0,0,0'}"/>`
    }
  }
  xml += '</cell-style>'
  return xml
}

/** 序列化单元格 value */
function buildValue(value, cellName, cellDef) {
  let xml = ''
  const v = value || { type: 'simple', value: '' }
  if (v.type === 'dataset') {
    if (!v.datasetName) throw new Error(`${cellName}单元格数据集属性不能为空！`)
    if (!v.property) throw new Error(`${cellName}单元格属性不能为空！`)
    if (!v.aggregate) throw new Error(`${cellName}单元格聚合方式属性不能为空！`)
    const mappingType = v.mappingType || 'simple'
    xml += `<dataset-value dataset-name="${encode(v.datasetName)}" aggregate="${v.aggregate}" property="${encode(v.property)}" order="${v.order || 'none'}" mapping-type="${mappingType}"`
    if (mappingType === 'dataset') {
      xml += ` mapping-dataset="${encode(v.mappingDataset)}" mapping-key-property="${encode(v.mappingKeyProperty)}" mapping-value-property="${encode(v.mappingValueProperty)}"`
    }
    xml += '>'
    xml += buildConditions(v.conditions)
    if (v.aggregate === 'customgroup') {
      for (const groupItem of v.groupItems || []) {
        xml += `<group-item name="${encode(groupItem.name)}">`
        for (const condition of groupItem.conditions || []) {
          xml += `<condition property="${encode(condition.left)}" op="${encode(condition.operation || condition.op)}" id="${condition.id}"`
          xml += condition.join ? ` join="${condition.join}">` : '>'
          xml += `<value><![CDATA[${condition.right == null ? '' : condition.right}]]></value></condition>`
        }
        xml += '</group-item>'
      }
    }
    if (mappingType === 'simple') {
      for (const item of v.mappingItems || []) {
        xml += `<mapping-item value="${encode(item.value)}" label="${encode(item.label)}"/>`
      }
    }
    xml += '</dataset-value>'
  } else if (v.type === 'expression') {
    if (!v.value) throw new Error(`${cellName}单元格表达式不能为空`)
    xml += `<expression-value><![CDATA[${v.value}]]></expression-value>`
  } else if (v.type === 'simple') {
    xml += `<simple-value><![CDATA[${v.value || ''}]]></simple-value>`
  } else if (v.type === 'image') {
    xml += `<image-value source="${v.source || 'text'}"`
    if (v.width) xml += ` width="${v.width}"`
    if (v.height) xml += ` height="${v.height}"`
    xml += `><text><![CDATA[${v.value || ''}]]></text></image-value>`
  } else if (v.type === 'zxing') {
    xml += `<zxing-value source="${v.source || 'text'}" category="${v.category || 'qrcode'}" width="${v.width || 80}" height="${v.height || 80}"`
    if (v.format) xml += ` format="${v.format}"`
    xml += `><text><![CDATA[${v.value || ''}]]></text></zxing-value>`
  } else if (v.type === 'slash') {
    xml += '<slash-value>'
    for (const slash of v.slashes || []) {
      xml += `<slash text="${encode(slash.text)}" x="${slash.x}" y="${slash.y}" degree="${slash.degree}"/>`
    }
    xml += `<base64-data><![CDATA[${v.base64Data || ''}]]></base64-data></slash-value>`
  } else if (v.type === 'chart') {
    xml += '<chart-value>'
    const chart = v.chart || {}
    const d = chart.dataset || {}
    xml += `<dataset dataset-name="${encode(d.datasetName)}" type="${d.type || ''}"`
    for (const prop of ['categoryProperty', 'seriesProperty', 'seriesType', 'seriesText', 'valueProperty', 'rProperty', 'xProperty', 'yProperty', 'collectType']) {
      if (d[prop]) xml += ` ${prop.replace(/[A-Z]/g, (m) => '-' + m.toLowerCase())}="${encode(d[prop])}"`
    }
    xml += '/>'
    for (const axis of ['xaxes', 'yaxes']) {
      const a = chart[axis]
      if (a) {
        xml += `<${axis}`
        if (a.rotation) xml += ` rotation="${a.rotation}"`
        xml += '>'
        if (a.scaleLabel) {
          xml += `<scale-label display="${a.scaleLabel.display}"`
          if (a.scaleLabel.labelString) xml += ` label-string="${encode(a.scaleLabel.labelString)}"`
          xml += '/>'
        }
        xml += `</${axis}>`
      }
    }
    for (const option of chart.options || []) {
      xml += `<option type="${option.type}"`
      if (option.position) xml += ` position="${option.position}"`
      if (option.display !== undefined && option.display !== null) xml += ` display="${option.display}"`
      if (option.duration) xml += ` duration="${option.duration}"`
      if (option.easing) xml += ` easing="${option.easing}"`
      if (option.text) xml += ` text="${encode(option.text)}"`
      xml += '/>'
    }
    for (const plugin of chart.plugins || []) {
      xml += `<plugin name="${plugin.name}" display="${plugin.display}"/>`
    }
    xml += '</chart-value>'
  }
  return xml
}

/**
 * 主序列化入口
 * @param {Object} report 报表数据对象
 * @param {Array} merges 合并单元格 [{row,col,rowspan,colspan}] (0-based)
 * @param {Object} rowBands 行 band 映射 {rowNumber(1-based): band}
 * @returns {String} encodeURIComponent 编码后的 XML
 */
export function tableToXml(report, merges = [], rowBands = {}) {
  const countRows = (report.rows || []).length
  const countCols = (report.columns || []).length
  let xml = '<?xml version="1.0" encoding="UTF-8"?><weixuan>'
  let cellXml = ''
  let rowsXml = ''
  let columnXml = ''

  // rows
  for (let i = 0; i < countRows; i++) {
    const row = report.rows[i]
    const height = row.height || 18
    const band = rowBands[row.rowNumber] || row.band
    if (band) {
      rowsXml += `<row row-number="${i + 1}" height="${height}" band="${band}"/>`
    } else {
      rowsXml += `<row row-number="${i + 1}" height="${height}"/>`
    }
  }
  // columns
  for (let i = 0; i < countCols; i++) {
    const col = report.columns[i]
    columnXml += `<column col-number="${i + 1}" width="${col.width || 30}"/>`
  }

  // 查找某格所在 merge 的 span (0-based)
  const findSpan = (r, c) => {
    for (const m of merges) {
      if (m.row === r && m.col === c) return { rowspan: m.rowspan || 0, colspan: m.colspan || 0 }
    }
    return { rowspan: 0, colspan: 0 }
  }
  const spanData = new Set()
  for (let i = 0; i < countRows; i++) {
    for (let j = 0; j < countCols; j++) {
      if (spanData.has(i + ',' + j)) continue
      const cellDef = report.cellsMap[(i + 1) + ',' + (j + 1)]
      if (!cellDef) continue
      const name = cellDef.name || `${String.fromCharCode(65 + j)}${i + 1}`
      let c = `<cell expand="${cellDef.expand || 'None'}" name="${encode(name)}" row="${i + 1}" col="${j + 1}"`
      if (cellDef.leftParentCellName) c += ` left-cell="${encode(cellDef.leftParentCellName)}"`
      if (cellDef.topParentCellName) c += ` top-cell="${encode(cellDef.topParentCellName)}"`
      if (cellDef.fillBlankRows) {
        c += ` fill-blank-rows="${cellDef.fillBlankRows}"`
        if (cellDef.multiple) c += ` multiple="${cellDef.multiple}"`
      }
      const span = findSpan(i, j)
      const rowSpan = span.rowspan || 0
      const colSpan = span.colspan || 0
      const endRow = i + Math.max(rowSpan, 1) - 1
      const endCol = j + Math.max(colSpan, 1) - 1
      for (let r = i; r <= endRow; r++) {
        for (let cc = j; cc <= endCol; cc++) spanData.add(r + ',' + cc)
      }
      if (rowSpan > 1) c += ` row-span="${rowSpan}"`
      if (colSpan > 1) c += ` col-span="${colSpan}"`
      if (cellDef.linkUrl) c += ` link-url="${encode(cellDef.linkUrl)}"`
      if (cellDef.linkTargetWindow) c += ` link-target-window="${encode(cellDef.linkTargetWindow)}"`
      c += '>'
      c += buildCellStyle(cellDef.cellStyle)
      for (const param of cellDef.linkParameters || []) {
        c += `<link-parameter name="${encode(param.name)}"><value><![CDATA[${param.value || ''}]]></value></link-parameter>`
      }
      c += buildValue(cellDef.value, name, cellDef)
      for (const pc of cellDef.conditionPropertyItems || []) {
        c += `<condition-property-item name="${encode(pc.name)}"`
        if (pc.rowHeight !== null && pc.rowHeight !== undefined && pc.rowHeight !== -1) c += ` row-height="${pc.rowHeight}"`
        if (pc.colWidth !== null && pc.colWidth !== undefined && pc.colWidth !== -1) c += ` col-width="${pc.colWidth}"`
        if (pc.newValue) c += ` new-value="${encode(pc.newValue)}"`
        if (pc.linkUrl) c += ` link-url="${encode(pc.linkUrl)}" link-target-window="${encode(pc.linkTargetWindow || '_self')}"`
        c += '>'
        if (pc.paging) c += `<paging position="${pc.paging.position}" line="${pc.paging.line}"/>`
        for (const param of pc.linkParameters || []) {
          c += `<link-parameter name="${encode(param.name)}"><value><![CDATA[${param.value || ''}]]></value></link-parameter>`
        }
        if (pc.cellStyle) c += buildCellStyle(pc.cellStyle, true)
        c += buildConditions(pc.conditions)
        c += '</condition-property-item>'
      }
      c += '</cell>'
      cellXml += c
    }
  }

  xml += cellXml
  xml += rowsXml
  xml += columnXml

  // header / footer
  for (const hf of ['header', 'footer']) {
    const part = report[hf]
    if (part && (part.left || part.center || part.right)) {
      xml += `<${hf} `
      for (const prop of ['fontFamily', 'fontSize', 'forecolor', 'bold', 'italic', 'underline', 'margin']) {
        if (part[prop]) xml += ` ${prop.replace(/[A-Z]/g, (m) => '-' + m.toLowerCase())}="${part[prop]}"`
      }
      xml += '>'
      if (part.left) xml += `<left><![CDATA[${part.left}]]></left>`
      if (part.center) xml += `<center><![CDATA[${part.center}]]></center>`
      if (part.right) xml += `<right><![CDATA[${part.right}]]></right>`
      xml += `</${hf}>`
    }
  }

  // datasources
  for (const datasource of report.datasources || []) {
    const type = datasource.type

    // API 数据源：url/method/content-type/body/json-path + header + dataset
    if (type === 'api') {
      let api = `<datasource name="${encode(datasource.name)}" type="api"`
      api += ` url="${encode(datasource.url || '')}" method="${encode(datasource.method || 'GET')}"`
      api += ` content-type="${encode(datasource.contentType || 'application/json')}"`
      if (datasource.body) api += ` body="${encode(datasource.body)}"`
      if (datasource.jsonPath) api += ` json-path="${encode(datasource.jsonPath)}"`
      api += '>'
      for (const [name, value] of Object.entries(datasource.headers || {})) {
        api += `<header name="${encode(name)}" value="${encode(value)}"/>`
      }
      for (const dataset of datasource.datasets || []) {
        let d = `<dataset name="${encode(dataset.name)}" type="api"`
        if (dataset.url) d += ` url="${encode(dataset.url)}"`
        if (dataset.method) d += ` method="${encode(dataset.method)}"`
        if (dataset.contentType) d += ` content-type="${encode(dataset.contentType)}"`
        if (dataset.jsonPath) d += ` json-path="${encode(dataset.jsonPath)}"`
        d += '>'
        for (const [name, value] of Object.entries(dataset.headers || {})) {
          d += `<header name="${encode(name)}" value="${encode(value)}"/>`
        }
        ;(dataset.fields || []).forEach((field, i) => { d += buildField(field, i) })
        d += '</dataset>'
        api += d
      }
      api += '</datasource>'
      xml += api
      continue
    }

    let ds = `<datasource name="${encode(datasource.name)}" type="${type}"`
    if (type === 'jdbc') {
      ds += ` username="${encode(datasource.username)}" password="${encode(datasource.password)}"`
      ds += ` url="${encode(datasource.url)}" driver="${encode(datasource.driver)}">`
      for (const dataset of datasource.datasets || []) {
        ds += `<dataset name="${encode(dataset.name)}" type="sql"><sql><![CDATA[${dataset.sql || ''}]]></sql>`
        (dataset.fields || []).forEach((field, i) => { ds += buildField(field, i) })
        for (const p of dataset.parameters || []) {
          ds += `<parameter name="${encode(p.name)}" type="${p.type}" default-value="${encode(p.defaultValue)}"/>`
        }
        ds += '</dataset>'
      }
    } else if (type === 'spring') {
      ds += ` bean="${encode(datasource.beanId)}">`
      for (const dataset of datasource.datasets || []) {
        ds += `<dataset name="${encode(dataset.name)}" type="bean" method="${encode(dataset.method)}" clazz="${encode(dataset.clazz)}">`
        (dataset.fields || []).forEach((field, i) => { ds += buildField(field, i) })
        ds += '</dataset>'
      }
    } else if (type === 'buildin') {
      ds += '>'
      for (const dataset of datasource.datasets || []) {
        ds += `<dataset name="${encode(dataset.name)}" type="sql"><sql><![CDATA[${dataset.sql || ''}]]></sql>`
        (dataset.fields || []).forEach((field, i) => { ds += buildField(field, i) })
        for (const p of dataset.parameters || []) {
          ds += `<parameter name="${encode(p.name)}" type="${p.type}" default-value="${encode(p.defaultValue)}"/>`
        }
        ds += '</dataset>'
      }
    } else {
      ds += '>'
    }
    ds += '</datasource>'
    xml += ds
  }

  // paper
  const paper = report.paper || {}
  const refresh = paper.htmlIntervalRefreshValue == null ? 0 : paper.htmlIntervalRefreshValue
  xml += `<paper type="${paper.paperType || 'A4'}" left-margin="${paper.leftMargin}" right-margin="${paper.rightMargin}"`
  xml += ` top-margin="${paper.topMargin}" bottom-margin="${paper.bottomMargin}" paging-mode="${paper.pagingMode}" fixrows="${paper.fixRows}"`
  xml += ` width="${paper.width}" height="${paper.height}" orientation="${paper.orientation}" html-report-align="${paper.htmlReportAlign}"`
  xml += ` bg-image="${paper.bgImage || ''}" html-interval-refresh-value="${refresh}" column-enabled="${paper.columnEnabled}"`
  if (paper.columnEnabled) xml += ` column-count="${paper.columnCount}" column-margin="${paper.columnMargin}"`
  xml += '></paper>'

  if (report.searchFormXml) xml += report.searchFormXml
  xml += '</weixuan>'
  return encodeURIComponent(xml)
}
