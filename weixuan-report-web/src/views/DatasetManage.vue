<template>
  <div class="mgmt-page">
    <div class="page-heading">
      <h1>数据集管理</h1>
      <p>定义 SQL / Bean 数据集，设计器中绑定的数据集来源于此</p>
    </div>

    <div class="mgmt-body">
      <div class="mgmt-panel">
        <div class="mgmt-toolbar">
          <div class="hp-search">
            <input v-model="keyword" placeholder="请输入数据集名称搜索" />
          </div>
          <select class="hp-select" v-model="filterDs">
            <option value="">全部数据源</option>
            <option v-for="ds in datasources" :key="ds.id" :value="ds.id">{{ ds.name }}</option>
          </select>
          <div class="hp-toolbar-spacer"></div>
          <button class="hp-btn primary" @click="openEdit()">＋ 新建数据集</button>
          <button class="hp-btn" @click="loadAll">⟳ 刷新</button>
        </div>

        <div class="mgmt-table-wrap">
          <table class="hp-table">
            <thead>
              <tr><th>名称</th><th>类型</th><th>所属数据源</th><th>字段</th><th>更新时间</th><th class="hp-col-ops">操作</th></tr>
            </thead>
            <tbody>
              <tr v-for="d in filtered" :key="d.id">
                <td><b>{{ d.name }}</b></td>
                <td><span class="hp-type-tag" :class="{ 'tag-blue': d.type === 'sql' }">{{ {sql:'SQL',api:'API',bean:'Bean'}[d.type] || d.type }}</span></td>
                <td>{{ dsName(d.datasourceId) }}</td>
                <td>{{ (d.fields || []).length }} 个</td>
                <td>{{ d.updateTime || '—' }}</td>
                <td class="hp-col-ops">
                  <button class="hp-link" @click="preview(d)">预览数据</button>
                  <button class="hp-link" @click="openEdit(d)">编辑</button>
                  <button class="hp-link danger" @click="remove(d)">删除</button>
                </td>
              </tr>
              <tr v-if="!filtered.length"><td colspan="6" class="hp-table-empty">暂无数据集，点击「新建数据集」开始定义</td></tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>

    <!-- 编辑弹窗 -->
    <div v-if="editDialog" class="hp-modal-mask" @click.self="editDialog = false">
      <div class="hp-modal edit-modal">
        <div class="hp-modal-head"><span>{{ editing?.id ? '编辑数据集' : '新建数据集' }}</span><button class="hp-modal-x" @click="editDialog = false">×</button></div>
        <div class="hp-modal-body">
          <div class="form-grid">
            <div class="prop-field">
              <label>数据集名称 <em>*</em></label>
              <input v-model="form.name" placeholder="如：ds_orders" />
            </div>
            <div class="prop-field">
              <label>类型</label>
              <select v-model="form.type">
                <option value="sql">SQL 查询</option>
                <option value="api">API 接口</option>
                <option value="bean">Java Bean</option>
              </select>
            </div>
            <template v-if="form.type === 'sql' || form.type === 'api'">
              <div class="prop-field span-2">
                <label>数据源 <em>*</em></label>
                <select v-model="form.datasourceId" @change="onDsChange">
                  <option value="">-- 选择数据源 --</option>
                  <option v-for="ds in datasources" :key="ds.id" :value="ds.id">{{ ds.name }} [{{ ds.type }}]</option>
                </select>
              </div>
              <div class="prop-field span-2" v-if="form.type === 'sql'">
                <label>SQL 语句</label>
                <textarea v-model="form.sql" rows="4" class="code-area" placeholder="select id, name, amount from orders"></textarea>
              </div>
              <div class="prop-field span-2" v-if="form.type === 'api'">
                <label>接口地址 <span class="label-tip">可选，留空则使用数据源的地址；支持 ${参数}</span></label>
                <input v-model="form.url" class="code-input" placeholder="留空继承数据源 API 地址" />
              </div>
              <div class="prop-field span-2">
                <label>字段（点击「解析字段」自动生成，也可手动编辑，逗号分隔）</label>
                <input v-model="fieldsText" placeholder="id, name, amount" />
              </div>
            </template>
            <template v-else>
              <div class="prop-field span-2">
                <label>类全名</label>
                <input v-model="form.clazz" placeholder="com.example.OrderService" />
              </div>
              <div class="prop-field span-2">
                <label>方法名</label>
                <input v-model="form.method" placeholder="loadOrders" />
              </div>
              <div class="prop-field span-2">
                <label>字段（逗号分隔）</label>
                <input v-model="fieldsText" placeholder="id, name, amount" />
              </div>
            </template>
          </div>

          <div v-if="fieldResult" class="test-result" :class="{ ok: fieldResult.ok, err: !fieldResult.ok }">
            {{ fieldResult.msg }}
          </div>
        </div>
        <div class="hp-modal-foot">
          <button class="hp-btn" v-if="form.type === 'sql' || form.type === 'api'" @click="parseFields" :disabled="parsing">{{ parsing ? '解析中…' : '解析字段' }}</button>
          <button class="hp-btn" v-if="editing?.id" @click="preview(editing)">预览数据</button>
          <div class="hp-toolbar-spacer"></div>
          <button class="hp-btn" @click="editDialog = false">取消</button>
          <button class="hp-btn primary" @click="save" :disabled="saving">{{ saving ? '保存中…' : '保存' }}</button>
        </div>
      </div>
    </div>

    <!-- 预览弹窗 -->
    <div v-if="previewDialog" class="hp-modal-mask" @click.self="previewDialog = false">
      <div class="hp-modal preview-modal">
        <div class="hp-modal-head"><span>数据预览 · {{ previewDs?.name }}</span><button class="hp-modal-x" @click="previewDialog = false">×</button></div>
        <div class="hp-modal-body">
          <div v-if="previewLoading" class="empty-hint">正在查询…</div>
          <div v-else-if="previewError" class="test-result err">{{ previewError }}</div>
          <div v-else class="preview-table-wrap">
            <table class="data-table">
              <thead><tr><th v-for="f in previewData.fields" :key="f">{{ f }}</th></tr></thead>
              <tbody>
                <tr v-for="(row, i) in previewData.data" :key="i">
                  <td v-for="f in previewData.fields" :key="f">{{ row[f] == null ? '' : row[f] }}</td>
                </tr>
              </tbody>
            </table>
            <p class="muted preview-note">共 {{ previewData.total }} 条，显示前 {{ previewData.currentTotal }} 条</p>
          </div>
        </div>
      </div>
    </div>

    <div v-if="toast" class="toast">{{ toast }}</div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { api } from '../api'

const route = useRoute()
const datasets = ref([])
const datasources = ref([])
const keyword = ref('')
const filterDs = ref('')
const editDialog = ref(false)
const editing = ref(null)
const form = ref(blankForm())
const fieldsText = ref('')
const saving = ref(false)
const parsing = ref(false)
const fieldResult = ref(null)
const previewDialog = ref(false)
const previewDs = ref(null)
const previewData = ref({ fields: [], data: [], total: 0, currentTotal: 0 })
const previewLoading = ref(false)
const previewError = ref('')
const toast = ref('')

function blankForm() {
  return { name: '', type: 'sql', datasourceId: '', sql: '', url: '', clazz: '', method: '', fields: [] }
}

const filtered = computed(() => {
  let list = datasets.value
  if (filterDs.value) list = list.filter((d) => d.datasourceId === filterDs.value)
  if (keyword.value.trim()) {
    const q = keyword.value.trim().toLowerCase()
    list = list.filter((d) => (d.name || '').toLowerCase().includes(q))
  }
  return list
})

function dsName(id) {
  return datasources.value.find((d) => d.id === id)?.name || '—'
}

async function loadAll() {
  try {
    const [setResp, dsResp] = await Promise.all([api.listDatasets(), api.listDatasources()])
    datasets.value = setResp.data || []
    datasources.value = dsResp.data || []
  } catch (e) { notify('加载失败：' + (e.message || e)) }
}

function openEdit(d) {
  editing.value = d || null
  form.value = d ? { ...blankForm(), ...d } : blankForm()
  fieldsText.value = (form.value.fields || []).join(', ')
  fieldResult.value = null
  // 处理从数据源页跳转过来的参数
  if (!d && route.query.ds) {
    form.value.datasourceId = route.query.ds
    const target = datasources.value.find((x) => x.id === route.query.ds)
    if (target?.type === 'api') {
      form.value.type = 'api'
      form.value.url = ''
    } else {
      form.value.sql = route.query.table ? `select * from ${route.query.table}` : ''
    }
  }
  editDialog.value = true
}

function onDsChange() {
  fieldResult.value = null
  const ds = datasources.value.find((x) => x.id === form.value.datasourceId)
  // 项目默认数据源在元数据里存为 buildin，同样走 SQL 数据集
  if (ds?.type === 'api') form.value.type = 'api'
  else if (ds && form.value.type === 'api') form.value.type = 'sql'
}

function connectionParam() {
  const ds = datasources.value.find((d) => d.id === form.value.datasourceId)
  if (!ds) return null
  return {
    type: ds.type === 'jdbc' ? 'jdbc' : 'buildin',
    driver: ds.driver, url: ds.url, username: ds.username, password: ds.password,
    name: ds.type === 'buildin' ? ds.name : (ds.bean || ds.name),
    customDriver: !!ds.customDriver,
    sql: form.value.sql || ''
  }
}

/** API 数据源的请求参数（url/headers 等从数据源继承，数据集可覆盖 url） */
function apiParam(ds) {
  return {
    url: form.value.url || ds.url || '',
    method: ds.method || 'GET',
    contentType: ds.contentType || 'application/json',
    jsonPath: ds.jsonPath || '',
    body: ds.body || '',
    headers: Array.isArray(ds.headers)
      ? Object.fromEntries(ds.headers.filter((h) => h?.name).map((h) => [h.name, h.value || '']))
      : (ds.headers || {}),
    params: {}
  }
}

/** 从数据源对象生成 API 预览参数（用于已保存的数据集） */
function apiParamFrom(ds, dataset) {
  return {
    url: dataset.url || ds.url || '',
    method: ds.method || 'GET',
    contentType: ds.contentType || 'application/json',
    jsonPath: ds.jsonPath || '',
    body: ds.body || '',
    headers: Array.isArray(ds.headers)
      ? Object.fromEntries(ds.headers.filter((h) => h?.name).map((h) => [h.name, h.value || '']))
      : (ds.headers || {}),
    params: {}
  }
}

async function parseFields() {
  if (!form.value.datasourceId) { notify('请先选择数据源'); return }
  const ds = datasources.value.find((x) => x.id === form.value.datasourceId)
  const isApi = ds?.type === 'api' || form.value.type === 'api'
  if (!isApi && !form.value.sql?.trim()) { notify('请输入 SQL 语句'); return }
  parsing.value = true
  fieldResult.value = null
  try {
    const resp = isApi ? await api.apiFields(apiParam(ds)) : await api.datasetFields(connectionParam())
    const data = typeof resp.data === 'string' ? JSON.parse(resp.data) : resp.data
    if (data?.error) {
      fieldResult.value = { ok: false, msg: '解析失败：' + data.error }
    } else {
      const names = (data || []).map((f) => f.name)
      fieldsText.value = names.join(', ')
      fieldResult.value = { ok: true, msg: `✓ 解析到 ${names.length} 个字段：${names.join(', ')}` }
    }
  } catch (e) { fieldResult.value = { ok: false, msg: '解析失败：' + (e.message || e) } }
  finally { parsing.value = false }
}

async function save() {
  if (!form.value.name?.trim()) { notify('请输入数据集名称'); return }
  if ((form.value.type === 'sql' || form.value.type === 'api') && !form.value.datasourceId) { notify('请选择数据源'); return }
  saving.value = true
  try {
    const item = { ...form.value }
    item.fields = fieldsText.value.split(/[,，]/).map((s) => s.trim()).filter(Boolean)
    item.updateTime = nowText()
    await api.saveDataset(item)
    editDialog.value = false
    notify('✓ 已保存数据集')
    await loadAll()
  } catch (e) { notify('保存失败：' + (e.message || e)) }
  finally { saving.value = false }
}

async function remove(d) {
  if (!confirm(`确定删除数据集「${d.name}」吗？`)) return
  try {
    await api.deleteDataset(d.id)
    notify('✓ 已删除')
    await loadAll()
  } catch (e) { notify('删除失败：' + (e.message || e)) }
}

async function preview(d) {
  previewDs.value = d
  previewDialog.value = true
  previewLoading.value = true
  previewError.value = ''
  try {
    const ds = datasources.value.find((x) => x.id === d.datasourceId)
    if (!ds) { previewError.value = '所属数据源不存在'; return }
    let resp
    if (d.type === 'api' || ds.type === 'api') {
      resp = await api.apiPreview(apiParamFrom(ds, d))
    } else if (d.type === 'sql') {
      const param = {
        type: ds.type === 'jdbc' ? 'jdbc' : 'buildin',
        driver: ds.driver, url: ds.url, username: ds.username, password: ds.password,
        name: ds.type === 'buildin' ? ds.name : (ds.bean || ds.name),
        customDriver: !!ds.customDriver,
        sql: d.sql || ''
      }
      resp = await api.datasetPreview(param)
    } else {
      previewError.value = 'Bean 数据集请在报表预览中查看实际数据'
      return
    }
    const data = typeof resp.data === 'string' ? JSON.parse(resp.data) : resp.data
    if (data?.error) previewError.value = data.error
    else previewData.value = data
  } catch (e) { previewError.value = e.message }
  finally { previewLoading.value = false }
}

function nowText() {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
}

let toastTimer = null
function notify(msg) {
  toast.value = msg
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { toast.value = '' }, 3200)
}

onMounted(loadAll)
</script>
