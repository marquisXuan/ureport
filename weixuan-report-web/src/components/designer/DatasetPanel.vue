<template>
  <aside class="dataset-panel">
    <div class="dp-head">
      <div class="dp-tabs">
        <button :class="{ active: tab === 'local' }" @click="tab = 'local'">本报表</button>
        <button :class="{ active: tab === 'global' }" @click="tab = 'global'">全局</button>
      </div>
      <button v-if="tab === 'local'" class="dp-add" @click="openEditor()" title="新增数据集">＋</button>
    </div>

    <!-- 本报表数据集 -->
    <div v-if="tab === 'local'" class="dp-body">
      <div v-if="!localDatasets.length" class="dp-empty">
        <p>暂无报表数据集</p>
        <button class="hp-btn primary" @click="openEditor()">＋ 新增数据集</button>
      </div>
      <div v-else class="dp-list">
        <div v-for="d in localDatasets" :key="d.key" class="dp-item" :class="{ active: isBound(d.name) }">
          <div class="dp-item-main" @click="toggleExpand(d)">
            <span class="dp-ico" :class="'t-' + d.type">{{ d.type === 'api' ? '⇄' : d.type === 'sql' ? '⌗' : '▤' }}</span>
            <span class="dp-item-info">
              <b>{{ d.name }}</b>
              <small>{{ d.sourceName }} · {{ d.fields.length }} 字段</small>
            </span>
            <span class="dp-expand-ico">{{ isExpanded(d) ? '▾' : '▸' }}</span>
          </div>
          <span v-if="isBound(d.name)" class="dp-bound" title="已被单元格引用">●</span>
          <div class="dp-item-actions">
            <button @click.stop="openEditor(d)" title="编辑">✎</button>
            <button @click.stop="remove(d)" title="删除">✕</button>
          </div>
          <!-- 字段树（可拖到单元格，嵌套默认展开） -->
          <div v-if="isExpanded(d)" class="dp-fields">
            <div v-for="row in flatFields(d)" :key="row.path" class="dp-field"
                 :class="{ 'dp-field-branch': row.isBranch }"
                 :style="{ paddingLeft: (6 + row.depth * 14) + 'px' }"
                 :draggable="!!row.field"
                 :title="row.field ? '拖到单元格：' + row.label : row.path"
                 @click="row.isBranch && toggleFieldNode(row, d)"
                 @dragstart="row.field && onFieldDragStart($event, d, row.field)">
              <span v-if="row.isBranch" class="dp-field-arrow">{{ row.expanded ? '▾' : '▸' }}</span>
              <span v-else class="dp-field-dot">·</span>
              <span class="dp-field-name">{{ row.label }}</span>
              <span v-if="row.field" class="dp-field-type">{{ row.type === 'date' ? '日' : row.type === 'number' ? '数' : '文' }}</span>
            </div>
            <div v-if="!d.rawFields.length" class="dp-fields-empty">无可见字段</div>
          </div>
        </div>
      </div>
    </div>

    <!-- 全局数据集 -->
    <div v-else class="dp-body">
      <p class="dp-tip">来自「数据集管理」，全应用共享。展开后可拖字段到单元格。</p>
      <div v-if="!globalDatasets.length" class="dp-empty"><p>暂无全局数据集</p></div>
      <div v-else class="dp-list">
        <div v-for="d in globalDatasets" :key="d.key" class="dp-item">
          <div class="dp-item-main" @click="toggleExpand(d)">
            <span class="dp-ico" :class="'t-' + d.type">{{ d.type === 'api' ? '⇄' : '⌗' }}</span>
            <span class="dp-item-info">
              <b>{{ d.name }}</b>
              <small>{{ d.sourceName }} · {{ d.fields.length }} 字段</small>
            </span>
            <span class="dp-expand-ico">{{ isExpanded(d) ? '▾' : '▸' }}</span>
          </div>
          <div v-if="isExpanded(d)" class="dp-fields">
            <div v-for="row in flatFields(d)" :key="row.path" class="dp-field"
                 :class="{ 'dp-field-branch': row.isBranch }"
                 :style="{ paddingLeft: (6 + row.depth * 14) + 'px' }"
                 :draggable="!!row.field"
                 :title="row.field ? '拖到单元格：' + row.label : row.path"
                 @click="row.isBranch && toggleFieldNode(row, d)"
                 @dragstart="row.field && onFieldDragStart($event, d, row.field)">
              <span v-if="row.isBranch" class="dp-field-arrow">{{ row.expanded ? '▾' : '▸' }}</span>
              <span v-else class="dp-field-dot">·</span>
              <span class="dp-field-name">{{ row.label }}</span>
              <span v-if="row.field" class="dp-field-type">{{ row.type === 'date' ? '日' : row.type === 'number' ? '数' : '文' }}</span>
            </div>
            <div v-if="!d.rawFields.length" class="dp-fields-empty">无可见字段</div>
          </div>
        </div>
      </div>
    </div>

    <!-- 数据集编辑弹窗（积木报表风格） -->
    <div v-if="editor" class="de-mask" @click.self="editor = null">
      <div class="de-dialog">
        <div class="de-head">
          <b>{{ editing ? '编辑数据集' : '新增数据集' }}</b>
          <button class="de-close" @click="editor = null">✕</button>
        </div>
        <div class="de-body">
          <!-- 名称 + 类型 同一行 -->
          <div class="de-form-grid">
            <div class="de-row">
              <label>数据集名称 <em>*</em></label>
              <input v-model="form.name" placeholder="如：订单列表" />
            </div>
            <div class="de-row">
              <label>数据类型</label>
              <div class="de-types">
                <button :class="{ active: form.type === 'api' }" @click="form.type = 'api'">API 数据集</button>
                <button :class="{ active: form.type === 'sql' }" @click="form.type = 'sql'">SQL 数据集</button>
              </div>
            </div>
          </div>

          <!-- API 配置 -->
          <template v-if="form.type === 'api'">
            <!-- 请求方式 + API 地址 同一行 -->
            <div class="de-form-grid de-form-api">
              <div class="de-row">
                <label>请求方式</label>
                <select v-model="form.method">
                  <option>GET</option><option>POST</option><option>PUT</option><option>DELETE</option>
                </select>
              </div>
              <div class="de-row">
                <label>API 地址 <em>*</em></label>
                <input v-model="form.url" class="code-input" placeholder="https://api.example.com/data?dept=${dept}" @blur="form.url = form.url.trim()" />
              </div>
            </div>
            <p class="de-hint" style="margin-top:-6px;margin-bottom:12px">参数用 <code>${参数名}</code> 占位，如 <code>?dept=${dept}</code>，可在预览时从 URL 传入</p>

            <!-- 请求信息（可折叠） -->
            <details class="de-fold">
              <summary>请求信息（Content-Type · JSON路径 · 请求头 · 参数）<span class="de-fold-badge" v-if="form.headers.length || form.params.length">{{ form.headers.length + form.params.length }}</span></summary>
              <div class="de-fold-body">
                <div class="de-form-grid">
                  <div class="de-row">
                    <label>Content-Type</label>
                    <select v-model="form.contentType">
                      <option value="application/json">application/json</option>
                      <option value="application/x-www-form-urlencoded">application/x-www-form-urlencoded</option>
                      <option value="text/plain">text/plain</option>
                    </select>
                  </div>
                  <div class="de-row">
                    <label>返回 JSON 路径</label>
                    <input v-model="form.jsonPath" class="code-input" placeholder="如 data.list（整个返回是数组则留空）" />
                  </div>
                </div>
                <!-- 请求头（表格） -->
                <div class="de-row">
                  <label>请求头（可选）</label>
                  <div class="de-grid de-grid-2">
                    <div class="de-grid-head"><span>名称</span><span>值（支持 ${参数}）</span><span></span></div>
                    <div v-for="(h, i) in form.headers" :key="i" class="de-grid-row">
                      <input v-model="h.name" :list="'header-names'" placeholder="输入或选择常用请求头" />
                      <input v-model="h.value" placeholder="如 Bearer ${token}" />
                      <button class="de-grid-del" @click="form.headers.splice(i, 1)">✕</button>
                    </div>
                    <div v-if="!form.headers.length" class="de-grid-empty">暂无请求头，点击下方添加</div>
                  </div>
                  <button class="de-grid-add" @click="form.headers.push({ name: '', value: '' })">＋ 添加请求头</button>
                  <datalist id="header-names">
                    <option v-for="h in commonHeaders" :key="h" :value="h"></option>
                  </datalist>
                </div>
                <!-- 参数字段（表格） -->
                <div class="de-row">
                  <label>参数字段（可选）</label>
                  <div class="de-grid de-grid-2">
                    <div class="de-grid-head"><span>参数名</span><span>默认值</span><span></span></div>
                    <div v-for="(p, i) in form.params" :key="i" class="de-grid-row">
                      <input v-model="p.name" placeholder="如 dept" />
                      <input v-model="p.value" placeholder="默认值（可选）" />
                      <button class="de-grid-del" @click="form.params.splice(i, 1)">✕</button>
                    </div>
                    <div v-if="!form.params.length" class="de-grid-empty">API 地址含 ${参数} 时解析会自动带出，也可手动添加</div>
                  </div>
                  <button class="de-grid-add" @click="form.params.push({ name: '', value: '' })">＋ 添加参数</button>
                </div>
              </div>
            </details>

            <div class="de-row" style="margin-top:10px">
              <button class="hp-btn" @click="apiParse" :disabled="parsing">{{ parsing ? '解析中…' : '⇄ API 解析字段' }}</button>
            </div>
          </template>

          <!-- SQL 配置 -->
          <template v-else>
            <div class="de-form-grid">
              <div class="de-row">
                <label>数据源</label>
                <select v-model="form.datasourceId">
                  <option value="">-- 选择已有数据源 --</option>
                  <option v-for="s in datasources" :key="s.id" :value="s.id">{{ s.name }}</option>
                </select>
              </div>
              <div class="de-row"><label></label><span class="de-hint-inline">选择数据源后解析字段</span></div>
            </div>
            <div class="de-row">
              <label>SQL 语句</label>
              <textarea v-model="form.sql" rows="2" class="code-input" placeholder="select id, name from orders"></textarea>
            </div>
            <div class="de-row">
              <button class="hp-btn" @click="sqlParse" :disabled="parsing">{{ parsing ? '解析中…' : '⇄ 解析字段' }}</button>
            </div>
          </template>

          <!-- 列表字段（表格：解析后自动填入，也可手动添加） -->
          <div class="de-row">
            <label>列表字段（{{ form.fields.length }}） <span class="de-hint-inline">API 解析后自动填入，字段名供引擎取值</span></label>
            <div class="de-grid de-grid-6">
              <div class="de-grid-head">
                <span>字段名</span><span>中文显示名</span><span>类型</span><span>格式化</span><span>显示</span><span></span>
              </div>
              <div v-for="(f, i) in form.fields" :key="i" class="de-grid-row">
                <input v-model="f.name" placeholder="字段名" />
                <input v-model="f.label" placeholder="中文名" />
                <select v-model="f.type" @change="onFieldType(f)">
                  <option value="string">文本</option>
                  <option value="number">数值</option>
                  <option value="date">日期</option>
                </select>
                <input v-model="f.format" :list="'fmt-' + f.type" :placeholder="formatPlaceholder(f.type)" />
                <input type="checkbox" v-model="f.visible" class="de-grid-check" />
                <button class="de-grid-del" @click="form.fields.splice(i, 1)">✕</button>
              </div>
              <div v-if="!form.fields.length" class="de-grid-empty">点击「API 解析字段」自动填入，或手动添加字段</div>
            </div>
            <button class="de-grid-add" @click="addField">＋ 添加字段</button>
            <p class="de-hint">格式化可直接输入或点输入框选预设（文本类型无需格式化）</p>
            <!-- 可编辑下拉预设 -->
            <datalist id="fmt-string"><option value=""></option></datalist>
            <datalist id="fmt-number">
              <option value="#,##0.00"><label>千分位保留2位</label></option>
              <option value="#,##0"><label>千分位整数</label></option>
              <option value="0.00"><label>保留2位小数</label></option>
              <option value="0"><label>整数</label></option>
              <option value="0.0%"><label>百分比(1位)</label></option>
              <option value="0.00%"><label>百分比(2位)</label></option>
              <option value="¥#,##0.00"><label>人民币金额</label></option>
            </datalist>
            <datalist id="fmt-date">
              <option value="yyyy-MM-dd"><label>年-月-日</label></option>
              <option value="yyyy-MM-dd HH:mm:ss"><label>完整日期时间</label></option>
              <option value="yyyy/MM/dd"><label>年/月/日</label></option>
              <option value="yyyy年MM月dd日"><label>中文日期</label></option>
              <option value="HH:mm:ss"><label>时分秒</label></option>
              <option value="yyyy-MM"><label>年-月</label></option>
            </datalist>
          </div>
          <div v-if="parseError" class="de-error">{{ parseError }}</div>
        </div>
        <div class="de-foot">
          <button class="hp-btn" @click="editor = null">取消</button>
          <button class="hp-btn primary" @click="save">确定</button>
        </div>
      </div>
    </div>
  </aside>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { useReportStore } from '../../stores/report'
import { api } from '../../api'

const emit = defineEmits(['bind', 'saved'])
const store = useReportStore()
const tab = ref('local')
const collapsedKeys = ref(new Set())  // 折叠的数据集 key（默认全部展开）
const collapsedFieldNodes = ref(new Set())  // 折叠的字段树节点
const editor = ref(null)
const editing = ref(null)
const parsing = ref(false)
const parseError = ref('')
const datasources = ref([])
const globalRaw = ref([])

function blankForm() {
  return { name: '', type: 'api', method: 'GET', url: '', contentType: 'application/json', jsonPath: '', body: '', headers: [], params: [], fields: [], datasourceId: '', sql: '' }
}
const form = ref(blankForm())

// 常用请求头预设（保留标准大小写，选中后用户仍可自由编辑）
const commonHeaders = [
  'Authorization', 'Content-Type', 'Accept', 'Accept-Language', 'User-Agent',
  'X-Requested-With', 'X-Api-Key', 'X-Token', 'X-Access-Token', 'Cookie',
  'Referer', 'Origin', 'Cache-Control', 'If-None-Match'
]

onMounted(async () => {
  try {
    const [dsResp, setResp] = await Promise.all([api.listDatasources(), api.listDatasets()])
    datasources.value = dsResp.data || []
    globalRaw.value = setResp.data || []
  } catch (e) { /* 忽略 */ }
})

/** 字段规范化为 {name,label,type,format,visible} */
function fieldObj(f) {
  if (typeof f === 'string') return { name: f, label: '', type: 'string', format: '', visible: true }
  return { name: f.name || '', label: f.label || '', type: f.type || 'string', format: f.format || '', visible: f.visible !== false }
}

// 本报表私有数据集：展开 report.datasources 的 datasets
const localDatasets = computed(() => {
  const out = []
  for (const ds of store.report.datasources || []) {
    for (const dataset of ds.datasets || []) {
      const rawFields = (dataset.fields || []).map(fieldObj)
      out.push({
        key: ds.name + '.' + dataset.name,
        name: dataset.name,
        sourceName: ds.name,
        type: dataset.type || ds.type || 'sql',
        fields: rawFields.filter((f) => f.visible).map((f) => f.name),
        rawFields: rawFields.filter((f) => f.visible),
        _ds: ds.name,
        _dataset: dataset
      })
    }
  }
  return out
})

// 全局数据集
const globalDatasets = computed(() => {
  const out = []
  for (const d of globalRaw.value) {
    const ds = datasources.value.find((s) => s.id === d.datasourceId)
    const rawFields = (d.fields || []).map(fieldObj)
    out.push({
      key: 'g.' + d.id,
      name: d.name,
      sourceName: ds?.name || 'ds',
      type: ds?.type === 'api' ? 'api' : 'sql',
      fields: rawFields.filter((f) => f.visible).map((f) => f.name),
      rawFields: rawFields.filter((f) => f.visible),
      _global: true
    })
  }
  return out
})

function fieldLabel(f) {
  return f.label ? f.label + '（' + f.name + '）' : f.name
}
// 数据集默认展开；点箭头折叠
function isExpanded(d) { return !collapsedKeys.value.has(d.key) }
function toggleExpand(d) {
  const s = new Set(collapsedKeys.value)
  if (s.has(d.key)) s.delete(d.key); else s.add(d.key)
  collapsedKeys.value = s
}
// 把点号路径字段（如 user.name）构建成树；叶子带 _field，分支带 children
function buildFieldTree(fields) {
  const roots = []
  for (const f of fields) {
    const parts = (f.name || '').split('.')
    let level = roots
    parts.forEach((part, idx) => {
      const isLeaf = idx === parts.length - 1
      let node = level.find((n) => n.key === part)
      if (!node) {
        node = { key: part, label: part, children: [], field: null }
        level.push(node)
      }
      if (isLeaf) node.field = f
      level = node.children
    })
  }
  return roots
}
// 把字段树扁平化成可渲染的行：{ path, depth, isBranch, expanded, field, label }
// 默认全部展开；折叠的节点不输出其子节点
function flatFields(d) {
  const roots = buildFieldTree(d.rawFields)
  const rows = []
  const walk = (nodes, depth, parentPath) => {
    for (const node of nodes) {
      const path = parentPath ? parentPath + '.' + node.key : node.key
      const nodeKey = d.key + '|' + path
      const isBranch = node.children.length > 0
      const expanded = !collapsedFieldNodes.value.has(nodeKey)
      const field = node.field
      rows.push({
        path, depth, isBranch, expanded, field,
        label: field ? fieldLabel(field) : node.label,
        type: field?.type || 'string'
      })
      if (isBranch && expanded) walk(node.children, depth + 1, path)
    }
  }
  walk(roots, 0, '')
  return rows
}
function toggleFieldNode(row, d) {
  const k = d.key + '|' + row.path
  const s = new Set(collapsedFieldNodes.value)
  if (s.has(k)) s.delete(k); else s.add(k)
  collapsedFieldNodes.value = s
}
function onFieldDragStart(e, d, f) {
  const payload = {
    datasetName: d.name,
    property: f.name,
    label: f.label || '',
    format: f.format || '',
    type: f.type || 'string',
    global: !!d._global
  }
  e.dataTransfer.setData('application/x-report-field', JSON.stringify(payload))
  e.dataTransfer.setData('text/plain', f.label || f.name)
  e.dataTransfer.effectAllowed = 'copy'
}

function isBound(name) {
  for (const cell of Object.values(store.report.cellsMap || {})) {
    if (cell.value?.type === 'dataset' && cell.value.datasetName === name) return true
  }
  return false
}

function openEditor(d) {
  parseError.value = ''
  if (d) {
    editing.value = d
    // 找到原始 datasource 与 dataset 恢复表单
    const ds = (store.report.datasources || []).find((x) => x.name === d._ds)
    form.value = Object.assign(blankForm(), {
      name: d.name,
      type: d.type,
      method: ds?.method || 'GET',
      url: d._dataset?.url || ds?.url || '',
      contentType: ds?.contentType || 'application/json',
      jsonPath: d._dataset?.jsonPath || ds?.jsonPath || '',
      body: ds?.body || '',
      headers: Object.entries(ds?.headers || {}).map(([name, value]) => ({ name, value })),
      params: (d._dataset?.parameters || []).map((p) => ({ name: p.name, value: p.defaultValue || '' })),
      fields: (d._dataset?.fields || []).map(normalizeField),
      datasourceId: '',
      sql: d._dataset?.sql || ''
    })
  } else {
    editing.value = null
    form.value = blankForm()
  }
  editor.value = form.value
}

/** 字段统一转成对象 {name,label,type,format,visible} */
function normalizeField(f) {
  if (typeof f === 'string') return { name: f, label: '', type: 'string', format: '', visible: true }
  return {
    name: f.name || '',
    label: f.label || f.title || '',
    type: f.type || 'string',
    format: f.format || '',
    visible: f.visible !== false
  }
}
function formatPlaceholder(type) {
  return type === 'date' ? 'yyyy-MM-dd' : type === 'number' ? '#,##0.00' : '（无需格式化）'
}
function onFieldType(f) {
  // 切换类型时给出默认格式，方便非技术人员
  if (f.type === 'date' && !f.format) f.format = 'yyyy-MM-dd'
  else if (f.type === 'number' && !f.format) f.format = '#,##0.00'
  else if (f.type === 'string') f.format = ''
}

function addField() {
  form.value.fields.push(normalizeField({ name: '', label: '', type: 'string', format: '', visible: true }))
}
function currentFields() {
  return form.value.fields.map(normalizeField).filter((f) => f.name)
}

function apiPayload() {
  const f = form.value
  const params = {}
  for (const p of f.params) if (p.name) params[p.name] = p.value || ''
  const headers = {}
  for (const h of f.headers) if (h.name) headers[h.name] = h.value || ''
  return { url: f.url, method: f.method, contentType: f.contentType, jsonPath: f.jsonPath, body: f.body, params, headers }
}

async function apiParse() {
  if (!form.value.url?.trim()) { parseError.value = '请先填写 API 地址'; return }
  parsing.value = true
  parseError.value = ''
  try {
    const resp = await api.apiFields(apiPayload())
    const fields = typeof resp.data === 'string' ? JSON.parse(resp.data) : resp.data
    if (!Array.isArray(fields) || !fields.length) { parseError.value = '未解析到字段，请检查地址与 JSON 格式'; return }
    // 保留用户已配置的中文名/类型/格式（按字段名匹配），新字段给默认
    const old = Object.fromEntries(form.value.fields.map((f) => [f.name, normalizeField(f)]))
    form.value.fields = fields.map((name) => old[name] || normalizeField(name))
  } catch (e) {
    parseError.value = '解析失败：' + (e.response?.data?.message || e.message)
  } finally { parsing.value = false }
}

async function sqlParse() {
  if (!form.value.datasourceId) { parseError.value = '请选择数据源'; return }
  if (!form.value.sql?.trim()) { parseError.value = '请填写 SQL'; return }
  const ds = datasources.value.find((s) => s.id === form.value.datasourceId)
  parsing.value = true
  parseError.value = ''
  try {
    const resp = await api.datasetFields({
      type: ds.type === 'jdbc' ? 'jdbc' : 'buildin',
      driver: ds.driver, url: ds.url, username: ds.username, password: ds.password,
      name: ds.type === 'buildin' ? ds.name : (ds.bean || ds.name),
      sql: form.value.sql, customDriver: ds.customDriver || false
    })
    const data = typeof resp.data === 'string' ? JSON.parse(resp.data) : resp.data
    if (data?.error) { parseError.value = data.error; return }
    const old = Object.fromEntries(form.value.fields.map((f) => [f.name, normalizeField(f)]))
    form.value.fields = (data.fields || []).map((name) => old[name] || normalizeField(name))
  } catch (e) {
    parseError.value = '解析失败：' + (e.response?.data?.message || e.message)
  } finally { parsing.value = false }
}

function save() {
  const f = form.value
  if (!f.name?.trim()) { parseError.value = '请填写数据集名称'; return }
  if (f.type === 'api' && !f.url?.trim()) { parseError.value = '请填写 API 地址'; return }
  if (f.type === 'sql' && !f.datasourceId) { parseError.value = '请选择数据源'; return }
  const fields = currentFields()
  if (!fields.length) { parseError.value = '请解析或填写至少一个字段'; return }

  const report = store.report
  report.datasources = report.datasources || []
  // 私有数据集统一放进名为 "__report__" 的数据源节点（报表内嵌，不污染全局）
  let ds = report.datasources.find((x) => x.name === '__report__')
  if (!ds) {
    ds = { name: '__report__', type: f.type === 'api' ? 'api' : 'jdbc', datasets: [] }
    report.datasources.push(ds)
  }
  const dataset = {
    name: f.name.trim(),
    type: f.type,
    fields: fields.map((f) => normalizeField(f)),
    parameters: (f.params || []).filter((p) => p.name).map((p) => ({ name: p.name, defaultValue: p.value || '' }))
  }
  if (f.type === 'api') {
    const url = f.url.trim()          // 自动去除前后空格（粘贴 URL 常带空格）
    const jsonPath = f.jsonPath?.trim() || ''
    const headers = Object.fromEntries((f.headers || []).filter((h) => h.name).map((h) => [h.name.trim(), h.value || '']))
    Object.assign(dataset, { url, method: f.method, contentType: f.contentType, jsonPath, headers })
    ds.url = url; ds.method = f.method; ds.contentType = f.contentType; ds.jsonPath = jsonPath
    ds.headers = headers
  } else {
    const source = datasources.value.find((s) => s.id === f.datasourceId)
    ds.type = 'jdbc'
    ds.driver = source?.driver || ''
    ds.url = source?.url || ''
    ds.username = source?.username || ''
    ds.password = source?.password || ''
    Object.assign(dataset, { sql: f.sql })
  }
  if (editing.value) {
    const idx = ds.datasets.findIndex((x) => x.name === editing.value.name)
    if (idx >= 0) ds.datasets.splice(idx, 1, dataset)
  } else {
    ds.datasets.push(dataset)
  }
  store.beginChange(); store.commit()
  editor.value = null
  store.message = '数据集已保存'
  // 通知外部自动持久化报表（数据集改动必须写进报表文件才不会丢）
  emit('saved')
}

function remove(d) {
  const ds = (store.report.datasources || []).find((x) => x.name === d._ds)
  if (!ds) return
  const idx = ds.datasets.findIndex((x) => x.name === d.name)
  if (idx >= 0) { store.beginChange(); ds.datasets.splice(idx, 1); store.commit(); emit('saved') }
}
</script>
