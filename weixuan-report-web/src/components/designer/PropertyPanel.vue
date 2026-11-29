<template>
  <aside class="property-panel">
    <div class="panel-header">
      <span>属性面板</span>
      <span v-if="hasCell" class="cell-badge">{{ cellName }}</span>
    </div>

    <div v-if="!hasCell" class="panel-empty">
      <div class="empty-icon">▦</div>
      <p>请选择一个单元格</p>
      <p class="muted">在左侧表格中点击单元格以编辑其属性</p>
    </div>

    <div v-else class="panel-body">
      <!-- 值类型 -->
      <section class="prop-section">
        <h4>单元格类型</h4>
        <div class="type-tabs">
          <button v-for="t in valueTypes" :key="t.value"
            :class="{ active: curValue.type === t.value }"
            @click="changeValueType(t.value)">{{ t.label }}</button>
        </div>

        <!-- simple -->
        <div v-if="curValue.type === 'simple'" class="prop-field">
          <label>文本内容</label>
          <textarea :value="curValue.value" rows="3" @input="updateValueField('value', $event.target.value)"></textarea>
        </div>

        <!-- expression -->
        <div v-if="curValue.type === 'expression'" class="prop-field">
          <label>表达式</label>
          <textarea :value="curValue.value" rows="3" placeholder="如: ds.field 或 if(...)" @input="updateValueField('value', $event.target.value)"></textarea>
          <button class="mini-btn" @click="validateExpr">校验表达式</button>
          <div v-if="validationMsg" class="validation" :class="validationOk ? 'ok' : 'err'">{{ validationMsg }}</div>
          <p class="muted" style="margin-top:6px">可用数据集字段：{{ availableExpressions.join('、') || '（暂无数据集）' }}</p>
        </div>

        <!-- dataset -->
        <div v-if="curValue.type === 'dataset'" class="dataset-editor">
          <div class="prop-field">
            <label>数据集 <em>*</em></label>
            <select :value="selectedDatasetFullName" @change="onDatasetChange($event.target.value)">
              <option value="">-- 选择数据集 --</option>
              <option v-for="ds in allDatasets" :key="ds.fullName" :value="ds.fullName">{{ ds.fullName }}</option>
            </select>
            <p class="muted" style="margin-top:4px">数据集来自「数据集管理」，格式：数据源.数据集</p>
          </div>
          <div class="prop-field">
            <label>属性字段 <em>*</em></label>
            <select :value="curValue.property" @change="onFieldChange($event.target.value)">
              <option value="">-- 选择字段 --</option>
              <option v-for="f in currentDatasetFields" :key="f.name" :value="f.name">{{ f.label ? f.label + '（' + f.name + '）' : f.name }}</option>
            </select>
          </div>
          <div class="prop-field">
            <label>聚合方式</label>
            <select :value="curValue.aggregate" @change="updateValueField('aggregate', $event.target.value)">
              <option v-for="a in aggregates" :key="a.value" :value="a.value">{{ a.label }}</option>
            </select>
          </div>
          <div class="prop-field">
            <label>排序</label>
            <select :value="curValue.order" @change="updateValueField('order', $event.target.value)">
              <option value="none">不排序</option>
              <option value="asc">升序</option>
              <option value="desc">降序</option>
            </select>
          </div>
        </div>

        <!-- image / zxing -->
        <div v-if="curValue.type === 'image' || curValue.type === 'zxing'" class="prop-field">
          <label>{{ curValue.type === 'image' ? '图片地址 / 表达式' : '二维码/条码内容' }}</label>
          <textarea :value="curValue.value" rows="2" :placeholder="curValue.type === 'image' ? '如: classpath:image/logo.png 或 ${ds.img}' : '如: ${ds.code} 或固定文本'" @input="updateValueField('value', $event.target.value)"></textarea>
          <div v-if="curValue.type === 'zxing'" class="prop-field">
            <label>码类型</label>
            <select :value="curValue.category" @change="updateValueField('category', $event.target.value)">
              <option value="qrcode">二维码 (QRCode)</option>
              <option value="barcode">条码 (Barcode)</option>
            </select>
          </div>
          <div class="field-row">
            <label>宽 <input type="number" :value="curValue.width" @input="updateValueField('width', +$event.target.value)" /></label>
            <label>高 <input type="number" :value="curValue.height" @input="updateValueField('height', +$event.target.value)" /></label>
          </div>
        </div>
      </section>

      <!-- 展开与父格（展开方向在「公式」页签） -->
      <section class="prop-section">
        <h4>展开与父格</h4>
        <div class="prop-field">
          <label>左父格</label>
          <input :value="curCell.leftParentCellName" placeholder="如 A1" @input="updateCellField('leftParentCellName', $event.target.value)" />
        </div>
        <div class="prop-field">
          <label>上父格</label>
          <input :value="curCell.topParentCellName" placeholder="如 A1" @input="updateCellField('topParentCellName', $event.target.value)" />
        </div>
        <div class="prop-field checkbox-field">
          <label><input type="checkbox" :checked="!!curCell.fillBlankRows" @change="updateCellField('fillBlankRows', $event.target.checked)" /> 填充空白行</label>
          <label v-if="curCell.fillBlankRows">倍数 <input type="number" :value="curCell.multiple" min="1" @input="updateCellField('multiple', +$event.target.value)" /></label>
        </div>
      </section>

      <!-- 行高（工具栏无此项，保留） -->
      <section class="prop-section">
        <h4>行高</h4>
        <div class="prop-field">
          <label>行高(pt)</label>
          <input type="number" step="0.1" :value="curStyle.lineHeight" @input="updateStyle('lineHeight', +$event.target.value)" />
        </div>
      </section>

    </div>
  </aside>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { useReportStore } from '../../stores/report'
import { cellName as makeCellName } from '../../utils/reportModel'
import { api } from '../../api'

const store = useReportStore()

const hasCell = computed(() => !!store.selectedCell)
const curCell = computed(() => store.selectedCell || {})
const curValue = computed(() => curCell.value?.value || { type: 'simple', value: '' })
const curStyle = computed(() => curCell.value?.cellStyle || {})
const cellName = computed(() => store.selected ? makeCellName(store.selected.row + 1, store.selected.col + 1) : '')

const valueTypes = [
  { value: 'simple', label: '文本' },
  { value: 'expression', label: '表达式' },
  { value: 'dataset', label: '数据集' },
  { value: 'image', label: '图片' },
  { value: 'zxing', label: '二维码' }
]
const aggregates = [
  { value: 'group', label: '分组' }, { value: 'select', label: '选择' }, { value: 'sum', label: '求和' },
  { value: 'avg', label: '平均' }, { value: 'max', label: '最大' }, { value: 'min', label: '最小' },
  { value: 'count', label: '计数' }, { value: 'customgroup', label: '自定义分组' }
]
// ============ 数据集（来自元数据管理）============
const metaDatasets = ref([])
const metaDatasources = ref([])

async function loadMeta() {
  try {
    const [dsResp, setResp] = await Promise.all([api.listDatasources(), api.listDatasets()])
    metaDatasources.value = dsResp.data || []
    metaDatasets.value = setResp.data || []
  } catch (e) { /* 忽略，仍可使用报表内数据集 */ }
}
onMounted(loadMeta)

/** 字段规范化：字符串 -> {name,label,type,format}；引擎取值只用 name */
function normField(f) {
  if (typeof f === 'string') return { name: f, label: '', type: 'string', format: '' }
  return { name: f.name || '', label: f.label || f.title || '', type: f.type || 'string', format: f.format || '' }
}
const allDatasets = computed(() => {
  const list = []
  // 1) 报表自身携带的数据源/数据集
  for (const ds of store.report.datasources || []) {
    for (const dataset of ds.datasets || []) {
      list.push({
        fullName: ds.name + '.' + dataset.name,
        dataName: dataset.name,
        fields: (dataset.fields || []).map(normField)
      })
    }
  }
  // 2) 元数据管理的数据集
  for (const d of metaDatasets.value) {
    const ds = metaDatasources.value.find((x) => x.id === d.datasourceId)
    const prefix = ds?.name || 'ds'
    list.push({ fullName: prefix + '.' + d.name, dataName: d.name, fields: (d.fields || []).map(normField) })
  }
  return list
})

// 下拉显示用 fullName（数据源.数据集），实际存储的 datasetName 是纯数据集名（引擎 datasetMap 的 key）
const selectedDatasetFullName = computed(() => {
  const stored = curValue.value?.datasetName
  if (!stored) return ''
  const hit = allDatasets.value.find((d) => d.dataName === stored)
  return hit ? hit.fullName : stored
})

const currentDatasetFields = computed(() => {
  const ds = allDatasets.value.find((d) => d.dataName === curValue.value?.datasetName || d.fullName === selectedDatasetFullName.value)
  return ds?.fields || []
})

const availableExpressions = computed(() => {
  const out = []
  for (const ds of allDatasets.value) {
    for (const f of ds.fields.slice(0, 3)) out.push(`${ds.dataName}.${f.name}`)
  }
  return out
})

// ============ 更新方法（关键修复：通过 store action 修改，而非直接赋值 computed）============
function updateValueField(key, value) {
  store.updateCellValueField(key, value)
}
function updateCellField(key, value) {
  store.updateCell({ [key]: value })
}
function updateStyle(key, value) {
  store.updateCell({ cellStyle: { [key]: value } })
}
function changeValueType(type) {
  store.changeCellValueType(type)
}
function onDatasetChange(fullName) {
  const hit = allDatasets.value.find((d) => d.fullName === fullName)
  // 引擎 datasetMap 的 key 是纯数据集名，不能带数据源前缀
  const dataName = hit ? hit.dataName : fullName
  store.updateCellValueField('datasetName', dataName)
  store.updateCellValueField('property', '')
  if (dataName) store.updateCell({ expand: 'Down' })
}
function onFieldChange(name) {
  store.updateCellValueField('property', name)
  // 按字段配置自动套用格式化（日期/数值），引擎渲染时真正生效
  const ds = allDatasets.value.find((d) => d.dataName === curValue.value?.datasetName || d.fullName === selectedDatasetFullName.value)
  const f = ds?.fields.find((x) => x.name === name)
  store.updateCell({ cellStyle: { format: f?.format || '' } })
}
const validationMsg = ref('')
const validationOk = ref(false)
async function validateExpr() {
  try {
    // 接口返回错误列表，空数组表示语法正确
    const resp = await api.scriptValidation(curValue.value?.value || '')
    const errs = resp.data
    validationOk.value = Array.isArray(errs) ? errs.length === 0 : true
    validationMsg.value = validationOk.value ? '✓ 表达式语法正确' : '✗ 表达式语法错误'
  } catch (e) {
    validationOk.value = false
    validationMsg.value = '校验失败: ' + (e.response?.data?.message || e.message)
  }
}
</script>
