<template>
  <div class="mgmt-page">
    <div class="page-heading">
      <h1>数据源管理</h1>
      <p>配置报表使用的数据源：API 接口（默认）或 JDBC 数据库</p>
    </div>

    <div class="mgmt-body">
      <div class="mgmt-panel">
        <div class="mgmt-toolbar">
          <div class="hp-search">
            <input v-model="keyword" placeholder="请输入数据源名称搜索" />
          </div>
          <select class="hp-select" v-model="filterType">
            <option value="">全部类型</option>
            <option value="api">API</option>
            <option value="jdbc">JDBC</option>
            <option value="buildin">内置</option>
          </select>
          <div class="hp-toolbar-spacer"></div>
          <button class="hp-btn primary" @click="openEdit()">＋ 新建数据源</button>
          <button class="hp-btn" @click="loadAll">⟳ 刷新</button>
        </div>

        <div class="mgmt-table-wrap">
          <table class="hp-table">
            <thead>
              <tr><th>名称</th><th>类型</th><th>地址 / 接口</th><th>数据集</th><th>更新时间</th><th class="hp-col-ops">操作</th></tr>
            </thead>
            <tbody>
              <tr v-for="ds in filtered" :key="ds.id">
                <td><b>{{ ds.name }}</b></td>
                <td><span class="hp-type-tag" :class="typeClass(ds.type)">{{ typeLabel(ds.type) }}</span></td>
                <td class="mono-cell ellipsis-cell" :title="endpoint(ds)">{{ endpoint(ds) }}</td>
                <td>{{ datasetCount(ds.id) }} 个</td>
                <td>{{ ds.updateTime || '—' }}</td>
                <td class="hp-col-ops">
                  <button class="hp-link" @click="testConn(ds)">测试</button>
                  <button class="hp-link" @click="viewTables(ds)" v-if="ds.type === 'jdbc'">表</button>
                  <button class="hp-link" @click="openEdit(ds)">编辑</button>
                  <button class="hp-link danger" @click="remove(ds)">删除</button>
                </td>
              </tr>
              <tr v-if="!filtered.length"><td colspan="6" class="hp-table-empty">暂无数据源，点击「新建数据源」开始配置</td></tr>
            </tbody>
          </table>
        </div>
      </div>

      <div class="dir-hint">
        <b>JDBC 驱动目录：</b><code>{{ driverDirPath }}</code> —— 把数据库驱动的 jar 放到此目录，重启后即可在驱动下拉中选择；也可直接填写驱动类名。
      </div>
    </div>

    <!-- 编辑弹窗 -->
    <div v-if="editDialog" class="hp-modal-mask" @click.self="editDialog = false">
      <div class="hp-modal edit-modal">
        <div class="hp-modal-head"><span>{{ editing?.id ? '编辑数据源' : '新建数据源' }}</span><button class="hp-modal-x" @click="editDialog = false">×</button></div>
        <div class="hp-modal-body">
          <div class="form-grid">
            <div class="prop-field">
              <label>数据源名称 <em>*</em></label>
              <input v-model="form.name" placeholder="如：订单系统API" />
            </div>
            <div class="prop-field">
              <label>类型</label>
              <select v-model="form.type">
                <option value="api">API 接口（默认）</option>
                <option value="jdbc">JDBC 数据库</option>
                <option value="buildin">内置数据源</option>
              </select>
            </div>
          </div>

          <!-- ============ API 配置 ============ -->
          <template v-if="form.type === 'api'">
            <div class="sub-title">API 配置</div>
            <div class="form-grid">
              <div class="prop-field span-2">
                <label>请求方法</label>
                <select v-model="form.method">
                  <option value="GET">GET</option>
                  <option value="POST">POST</option>
                  <option value="PUT">PUT</option>
                  <option value="DELETE">DELETE</option>
                </select>
              </div>
              <div class="prop-field span-2">
                <label>API 地址 <em>*</em> <span class="label-tip">支持 ${参数} —— 从报表 URL 获取</span></label>
                <input v-model="form.url" class="code-input" placeholder="http://api.example.com/orders?dept=${dept}" />
              </div>
              <div class="prop-field span-2">
                <label>URL 参数（报表 URL 中可传入）</label>
                <div class="param-list">
                  <div v-for="(p, i) in form.urlParams" :key="i" class="kv-row">
                    <input v-model="p.name" placeholder="参数名，如 dept" />
                    <input v-model="p.value" placeholder="默认值（可选）" />
                    <button @click="form.urlParams.splice(i,1)" title="删除">×</button>
                  </div>
                  <button class="mini-btn" @click="form.urlParams.push({name:'',value:''})">＋ 添加参数</button>
                </div>
              </div>
              <div class="prop-field">
                <label>Content-Type</label>
                <select v-model="form.contentType">
                  <option value="application/json">application/json</option>
                  <option value="application/x-www-form-urlencoded">application/x-www-form-urlencoded</option>
                  <option value="text/plain">text/plain</option>
                  <option value="application/xml">application/xml</option>
                </select>
              </div>
              <div class="prop-field">
                <label>返回 JSON 路径 <span class="label-tip">如 data.list</span></label>
                <input v-model="form.jsonPath" placeholder="留空=整个响应为数组" />
              </div>
              <div class="prop-field span-2" v-if="form.method === 'POST' || form.method === 'PUT'">
                <label>请求体（支持 ${参数}）</label>
                <textarea v-model="form.body" rows="3" class="code-area" placeholder='{"dept":"${dept}"}'></textarea>
              </div>
              <div class="prop-field span-2">
                <label>自定义请求头</label>
                <div class="param-list">
                  <div v-for="(h, i) in form.headers" :key="i" class="kv-row">
                    <input v-model="h.name" placeholder="Header 名，如 Authorization" />
                    <input v-model="h.value" placeholder="值，支持 ${参数}" />
                    <button @click="form.headers.splice(i,1)" title="删除">×</button>
                  </div>
                  <button class="mini-btn" @click="form.headers.push({name:'',value:''})">＋ 添加请求头</button>
                </div>
              </div>
            </div>
          </template>

          <!-- ============ JDBC 配置 ============ -->
          <template v-else-if="form.type === 'jdbc'">
            <div class="sub-title">JDBC 配置</div>
            <div class="form-grid">
              <div class="prop-field span-2">
                <label>驱动类</label>
                <select v-model="form.driver" @change="onDriverSelect">
                  <option value="">-- 选择或手动填写 --</option>
                  <option v-for="d in drivers" :key="d.clazz" :value="d.clazz">
                    {{ d.label }} ({{ d.clazz }}){{ d.available === 'true' ? '' : ' · 需放入驱动目录' }}
                  </option>
                </select>
                <input v-model="form.driver" class="code-input" style="margin-top:6px" placeholder="或直接输入驱动类名，如 com.mysql.cj.jdbc.Driver" />
              </div>
              <div class="prop-field span-2">
                <label>JDBC URL <em>*</em></label>
                <input v-model="form.url" class="code-input" placeholder="jdbc:mysql://host:3306/db" />
              </div>
              <div class="prop-field">
                <label>用户名</label>
                <input v-model="form.username" />
              </div>
              <div class="prop-field">
                <label>密码</label>
                <input v-model="form.password" type="password" />
              </div>
              <div class="prop-field span-2">
                <label class="check-label"><input type="checkbox" v-model="form.customDriver" /> 从驱动目录加载驱动 jar（适用于未放进 classpath 的驱动）</label>
              </div>
            </div>
          </template>

          <!-- ============ 内置配置 ============ -->
          <template v-else>
            <div class="sub-title">内置数据源</div>
            <div class="form-grid">
              <div class="prop-field span-2">
                <label>内置数据源名称</label>
                <select v-model="form.name">
                  <option value="">-- 选择 --</option>
                  <option v-for="n in buildinNames" :key="n" :value="n">{{ n }}</option>
                </select>
              </div>
            </div>
          </template>

          <div class="prop-field span-2" style="margin-top:14px">
            <label>备注</label>
            <input v-model="form.remark" placeholder="可选" />
          </div>

          <div v-if="testResult" class="test-result" :class="{ ok: testResult.result, err: !testResult.result }">
            {{ testResult.result ? '✓ 连接成功' + (testResult.rows !== undefined ? '，返回 ' + testResult.rows + ' 行' : '') : '✗ ' + (testResult.error || testResult.errorInfo || '失败') }}
            <pre v-if="testResult.sample">{{ testResult.sample }}</pre>
          </div>
        </div>
        <div class="hp-modal-foot">
          <button class="hp-btn" @click="testConn(form)" :disabled="testing">{{ testing ? '测试中…' : '测试连接' }}</button>
          <div class="hp-toolbar-spacer"></div>
          <button class="hp-btn" @click="editDialog = false">取消</button>
          <button class="hp-btn primary" @click="save" :disabled="saving">{{ saving ? '保存中…' : '保存' }}</button>
        </div>
      </div>
    </div>

    <!-- 表浏览弹窗 -->
    <div v-if="tablesDialog" class="hp-modal-mask" @click.self="tablesDialog = false">
      <div class="hp-modal">
        <div class="hp-modal-head"><span>{{ currentDs?.name }} · 数据库表</span><button class="hp-modal-x" @click="tablesDialog = false">×</button></div>
        <div class="hp-modal-body">
          <div v-if="tablesLoading" class="empty-hint">正在读取表…</div>
          <div v-else-if="tablesError" class="test-result err">{{ tablesError }}</div>
          <div v-else class="table-list">
            <div v-for="t in tables" :key="t.name" class="table-list-item">
              <span>▦ {{ t.name }}</span><span class="muted">{{ t.type }}</span>
              <button class="hp-link" @click="useTable(t.name)">建数据集</button>
            </div>
            <div v-if="!tables.length" class="empty-hint">未发现表</div>
          </div>
        </div>
      </div>
    </div>

    <div v-if="toast" class="toast">{{ toast }}</div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'

const router = useRouter()
const list = ref([])
const datasetCounts = ref({})
const keyword = ref('')
const filterType = ref('')
const editDialog = ref(false)
const editing = ref(null)
const form = ref(blankForm())
const saving = ref(false)
const testing = ref(false)
const testResult = ref(null)
const tablesDialog = ref(false)
const currentDs = ref(null)
const tables = ref([])
const tablesLoading = ref(false)
const tablesError = ref('')
const buildinNames = ref([])
const drivers = ref([])
const driverDirPath = ref('')
const toast = ref('')

function blankForm() {
  return {
    name: '', type: 'api', method: 'GET', url: '', contentType: 'application/json',
    jsonPath: '', body: '', headers: [], urlParams: [],
    driver: '', username: '', password: '', customDriver: true, bean: '', remark: ''
  }
}

const filtered = computed(() => {
  let l = list.value
  if (filterType.value) l = l.filter((d) => d.type === filterType.value)
  if (keyword.value.trim()) {
    const q = keyword.value.trim().toLowerCase()
    l = l.filter((d) => (d.name || '').toLowerCase().includes(q))
  }
  return l
})

function typeLabel(t) { return { api: 'API', jdbc: 'JDBC', buildin: '内置', spring: 'Bean' }[t] || t || '—' }
function typeClass(t) { return { api: 'tag-blue', jdbc: 'tag-green' }[t] || '' }
function datasetCount(id) { return datasetCounts.value[id] || 0 }
function endpoint(ds) {
  if (ds.type === 'api') return `${ds.method || 'GET'} ${ds.url || ''}`
  if (ds.type === 'jdbc') return ds.url || ''
  return ds.bean || ds.name || ''
}

function defaultDriver(url) {
  const u = (url || '').toLowerCase()
  if (u.startsWith('jdbc:mysql')) return 'com.mysql.cj.jdbc.Driver'
  if (u.startsWith('jdbc:postgresql')) return 'org.postgresql.Driver'
  if (u.startsWith('jdbc:oracle')) return 'oracle.jdbc.OracleDriver'
  if (u.startsWith('jdbc:sqlserver')) return 'com.microsoft.sqlserver.jdbc.SQLServerDriver'
  if (u.startsWith('jdbc:h2')) return 'org.h2.Driver'
  return ''
}

async function loadAll() {
  try {
    const [dsResp, setResp] = await Promise.all([api.listDatasources(), api.listDatasets()])
    list.value = dsResp.data || []
    const counts = {}
    for (const d of (setResp.data || [])) counts[d.datasourceId] = (counts[d.datasourceId] || 0) + 1
    datasetCounts.value = counts
  } catch (e) { notify('加载失败：' + (e.message || e)) }
}

function openEdit(ds) {
  const base = blankForm()
  editing.value = ds || null
  if (ds) {
    form.value = { ...base, ...ds }
    form.value.headers = (ds.headers || []).map((h) => ({ ...h }))
    form.value.urlParams = (ds.urlParams || []).map((p) => ({ ...p }))
  } else {
    form.value = base
  }
  testResult.value = null
  editDialog.value = true
}

function onDriverSelect() {
  if (form.value.driver && !form.value.url) {
    const d = drivers.value.find((x) => x.clazz === form.value.driver)
    if (d?.label?.includes('MySQL')) form.value.url = 'jdbc:mysql://localhost:3306/'
  }
}

/** 组装为后端需要的参数 */
function toPayload(f) {
  const payload = { ...f }
  // headers 数组 → 对象
  const headerObj = {}
  for (const h of (f.headers || [])) if (h.name?.trim()) headerObj[h.name.trim()] = h.value || ''
  payload.headers = headerObj
  // 运行时参数：urlParams 的默认值
  const params = {}
  for (const p of (f.urlParams || [])) if (p.name?.trim()) params[p.name.trim()] = p.value || ''
  if (f.type === 'api') {
    return {
      url: f.url, method: f.method, contentType: f.contentType,
      jsonPath: f.jsonPath, body: f.body, headers: headerObj, params
    }
  }
  return {
    type: f.type === 'jdbc' ? 'jdbc' : 'buildin',
    driver: f.driver, url: f.url, username: f.username, password: f.password,
    name: f.type === 'buildin' ? f.name : (f.bean || f.name),
    customDriver: !!f.customDriver
  }
}

async function testConn(ds) {
  testing.value = true
  testResult.value = null
  try {
    const payload = toPayload(ds)
    const call = ds.type === 'api' ? api.apiTest(payload)
      : (ds.type === 'jdbc' ? api.testDatasource(payload) : api.testDatasource(payload))
    const resp = await call
    const data = typeof resp.data === 'string' ? JSON.parse(resp.data) : resp.data
    testResult.value = data
    if (!data.result && !data.error) testResult.value = { result: false, error: data.errorInfo || '连接失败' }
  } catch (e) { testResult.value = { result: false, error: e.message } }
  finally { testing.value = false }
}

async function save() {
  if (!form.value.name?.trim()) { notify('请输入数据源名称'); return }
  const f = form.value
  if (f.type === 'api' && !f.url?.trim()) { notify('请输入 API 地址'); return }
  if (f.type === 'jdbc' && (!f.url?.trim() || !f.driver?.trim())) { notify('请输入 JDBC URL 和驱动类'); return }
  saving.value = true
  try {
    const item = { ...f }
    item.updateTime = nowText()
    await api.saveDatasource(item)
    editDialog.value = false
    notify('✓ 已保存数据源')
    await loadAll()
  } catch (e) { notify('保存失败：' + (e.message || e)) }
  finally { saving.value = false }
}

async function remove(ds) {
  if (!confirm(`确定删除数据源「${ds.name}」吗？其下的数据集也会一并删除。`)) return
  try {
    await api.deleteDatasource(ds.id)
    notify('✓ 已删除')
    await loadAll()
  } catch (e) { notify('删除失败：' + (e.message || e)) }
}

async function viewTables(ds) {
  currentDs.value = ds
  tablesDialog.value = true
  tablesLoading.value = true
  tablesError.value = ''
  try {
    const resp = await api.datasourceTables(toPayload(ds))
    const data = typeof resp.data === 'string' ? JSON.parse(resp.data) : resp.data
    if (data?.error) { tablesError.value = data.error; tables.value = [] }
    else tables.value = data || []
  } catch (e) { tablesError.value = e.message }
  finally { tablesLoading.value = false }
}

function useTable(tableName) {
  tablesDialog.value = false
  router.push({ path: '/dataset', query: { ds: currentDs.value?.id, table: tableName } })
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

onMounted(async () => {
  await loadAll()
  try {
    buildinNames.value = (await api.buildinNames()).data || []
    drivers.value = (await api.drivers()).data || []
    driverDirPath.value = (await api.driverDir()).data?.path || ''
  } catch (e) { /* ignore */ }
})
</script>
