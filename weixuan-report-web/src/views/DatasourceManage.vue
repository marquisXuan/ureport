<template>
  <div class="mgmt-page">
    <div class="page-heading">
      <h1>数据源管理</h1>
      <p>配置报表使用的数据源：项目默认数据源、API 接口或 JDBC 数据库</p>
    </div>

    <div class="mgmt-body">
      <div class="mgmt-panel">
        <div class="mgmt-toolbar">
          <div class="hp-search">
            <input v-model="keyword" placeholder="请输入数据源名称搜索" />
          </div>
          <select class="hp-select" v-model="filterType">
            <option value="">全部类型</option>
            <option value="host">项目默认</option>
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
                <td><span class="hp-type-tag" :class="typeClass(ds.type, ds)">{{ typeLabel(ds.type, ds) }}</span></td>
                <td class="mono-cell ellipsis-cell" :title="endpoint(ds)">{{ endpoint(ds) }}</td>
                <td>{{ datasetCount(ds.id) }} 个</td>
                <td>{{ ds.updateTime || '—' }}</td>
                <td class="hp-col-ops">
                  <button class="hp-link" @click="testConn(ds)">测试</button>
                  <button class="hp-link" @click="viewTables(ds)" v-if="ds.type === 'jdbc' || ds.host">表</button>
                  <button class="hp-link" @click="openEdit(ds)">编辑</button>
                  <button class="hp-link danger" @click="remove(ds)">删除</button>
                </td>
              </tr>
              <tr v-if="!filtered.length"><td colspan="6" class="hp-table-empty">暂无数据源，点击「新建数据源」开始配置</td></tr>
            </tbody>
          </table>
        </div>
      </div>

      <!-- 驱动说明：默认只讲「项目默认数据源」，放 jar 的说明折叠且限定场景 -->
      <div class="dir-hint" v-if="defaultDs.available">
        <b>项目默认数据源：</b>已检测到当前项目主数据源 <code>{{ defaultDs.url || '…' }}</code>
        （{{ defaultDs.product || '数据库' }}，用户 {{ defaultDs.username || '—' }}）。
        新建数据源时直接选「项目默认数据源」即可，<b>无需放置驱动 jar</b>，也无需填写 URL 和账号密码。
        <a class="hint-link" href="javascript:;" @click="showDriverHelp = !showDriverHelp">
          {{ showDriverHelp ? '收起外接数据库说明 ▲' : '连接其它数据库的驱动说明 ▼' }}
        </a>
        <div v-if="showDriverHelp" class="driver-help">
          只有连接<b>本项目以外</b>的数据库、且对应 JDBC 驱动未包含在项目依赖里时，才需要把驱动 jar 放到
          <code>{{ driverDirPath }}</code> 并重启服务；项目自带的驱动（例如瀚高的 PostgreSQL 兼容驱动）不需要这一步。
        </div>
      </div>
      <div class="dir-hint" v-else>
        <b>外接数据库驱动：</b>若 JDBC 驱动不在项目依赖中，才需要把 jar 放到
        <code>{{ driverDirPath }}</code> 后重启；项目自带的驱动无需此步骤。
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
              <input v-model="form.name" :disabled="form.type === 'host'" placeholder="如：订单系统API" />
              <div v-if="form.type === 'host'" class="field-note">默认数据源使用固定名称，无需修改</div>
            </div>
            <div class="prop-field">
              <label>类型</label>
              <select v-model="form.type" @change="onTypeChange">
                <option value="host">项目默认数据源（推荐，无需驱动）</option>
                <option value="api">API 接口</option>
                <option value="jdbc">JDBC 数据库</option>
                <option value="buildin">内置数据源</option>
              </select>
            </div>
          </div>

          <!-- ============ 项目默认数据源 ============ -->
          <template v-if="form.type === 'host'">
            <div class="sub-title">项目默认数据源</div>
            <div class="host-card">
              <div class="host-card-title">✓ 复用当前项目已配置的主数据源，无需任何连接配置</div>
              <div class="host-kv"><span>连接地址</span><code>{{ defaultDs.url || '—' }}</code></div>
              <div class="host-kv"><span>数据库</span><span>{{ defaultDs.product || '—' }} <span v-if="defaultDs.driverName" class="muted">（{{ defaultDs.driverName }}）</span></span></div>
              <div class="host-kv"><span>用户</span><span>{{ defaultDs.username || '—' }}</span></div>
              <p class="host-note">驱动由项目依赖提供，取数直接使用项目连接池；切换部署环境时连接信息随项目配置自动生效。</p>
              <div v-if="!defaultDs.available" class="driver-warn">未检测到项目主数据源，请确认宿主工程已配置 spring.datasource.*。</div>
              <div v-else-if="defaultDs.error" class="driver-warn">读取连接信息失败：{{ defaultDs.error }}（仍可保存，取数时会再次尝试）</div>
            </div>
          </template>

          <!-- ============ API 配置 ============ -->
          <template v-else-if="form.type === 'api'">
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
            <div class="quick-bar">
              <span class="quick-label">填写方式</span>
              <label class="radio-chip" :class="{ active: urlMode === 'quick' }">
                <input type="radio" value="quick" v-model="urlMode" /> 快捷生成（推荐）
              </label>
              <label class="radio-chip" :class="{ active: urlMode === 'manual' }">
                <input type="radio" value="manual" v-model="urlMode" /> 手动填写完整 URL
              </label>
            </div>

            <!-- 快捷模式：只填 IP / 端口 / 库名，URL 与驱动自动带出 -->
            <template v-if="urlMode === 'quick'">
              <div class="form-grid">
                <div class="prop-field span-2">
                  <label>数据库类型 <span class="label-tip">选择后自动带出驱动类和默认端口</span></label>
                  <select v-model="quick.dbType" @change="onDbTypeChange">
                    <option value="">-- 请选择数据库类型 --</option>
                    <option v-for="t in sortedDbTypes" :key="t.key" :value="t.key">
                      {{ t.label }}{{ t.available ? ' · 驱动已就绪' : ' · 需外部驱动 jar' }}
                    </option>
                  </select>
                </div>
                <div class="prop-field">
                  <label>主机 IP / 域名 <em>*</em></label>
                  <input v-model="quick.host" @input="syncQuick" placeholder="如 192.168.1.88" />
                </div>
                <div class="prop-field">
                  <label>端口</label>
                  <input v-model="quick.port" @input="syncQuick" :placeholder="selectedDbType && selectedDbType.port ? String(selectedDbType.port) : '可留空'" />
                </div>
                <div class="prop-field span-2">
                  <label>数据库名 <em>*</em> <span class="label-tip">Oracle 填 SID / 服务名，SQL Server 填库名</span></label>
                  <input v-model="quick.database" @input="syncQuick" placeholder="如 archives" />
                </div>
                <div class="prop-field span-2">
                  <label>额外连接参数（可选）<span class="label-tip">如 useSSL=false&amp;serverTimezone=Asia/Shanghai</span></label>
                  <input v-model="quick.params" @input="syncQuick" class="code-input" placeholder="留空即可" />
                </div>
                <div class="prop-field span-2">
                  <label>JDBC URL（自动生成）</label>
                  <div class="url-preview">
                    <input :value="generatedUrl" readonly class="code-input" placeholder="填好上方信息后自动生成" />
                    <button class="mini-btn" type="button" @click="copyUrl" :disabled="!generatedUrl">复制</button>
                  </div>
                  <div class="field-note">
                    驱动类：<code>{{ form.driver || '—' }}</code>
                    <span v-if="selectedDbType && selectedDbType.builtIn" class="badge ok">项目已自带</span>
                    <span v-else-if="selectedDbType && selectedDbType.available" class="badge ok">驱动目录已提供</span>
                  </div>
                </div>
                <div class="prop-field">
                  <label>用户名</label>
                  <input v-model="form.username" />
                </div>
                <div class="prop-field">
                  <label>密码</label>
                  <input v-model="form.password" type="password" />
                </div>
              </div>

              <!-- 只有驱动确实缺失时才提示放 jar -->
              <div v-if="needExternalDriver" class="driver-warn">
                未在项目依赖或驱动目录中找到 <b>{{ selectedDbType.label }}</b> 的驱动类
                <code>{{ form.driver }}</code>。若连接的是本项目以外的数据库，请把对应 jar 放到
                <code>{{ driverDirPath }}</code> 后重启服务；
                也可以改选标注「驱动已就绪」的类型（瀚高建议使用 PostgreSQL 兼容驱动）。
              </div>
            </template>

            <!-- 手动模式：完整 URL + 驱动类名 -->
            <template v-else>
              <div class="form-grid">
                <div class="prop-field span-2">
                  <label>驱动类名 <em>*</em></label>
                  <select v-model="form.driver">
                    <option value="">-- 选择已知驱动或手动填写 --</option>
                    <option v-for="d in drivers" :key="d.clazz" :value="d.clazz">
                      {{ d.label }} ({{ d.clazz }}){{ d.available === 'true' ? ' · 已就绪' : ' · 需外部 jar' }}
                    </option>
                  </select>
                  <input v-model="form.driver" class="code-input" style="margin-top:6px" placeholder="或直接输入驱动类名，如 org.postgresql.Driver" />
                </div>
                <div class="prop-field span-2">
                  <label>JDBC URL <em>*</em></label>
                  <input v-model="form.url" class="code-input" placeholder="jdbc:postgresql://192.168.1.88:5866/archives" />
                  <div class="field-note">不确定格式？切换到「快捷生成」，只填 IP、端口、数据库名即可。</div>
                </div>
                <div class="prop-field">
                  <label>用户名</label>
                  <input v-model="form.username" />
                </div>
                <div class="prop-field">
                  <label>密码</label>
                  <input v-model="form.password" type="password" />
                </div>
              </div>
            </template>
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
import { ref, computed, onMounted, watch } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'

/** 与后端 HostDefaultDatasource.NAME 保持一致 */
const HOST_DS_NAME = '项目默认数据源'

/** 后端 /meta/dbTypes 不可用时的兜底元数据（保证独立运行也能快捷生成） */
const FALLBACK_DB_TYPES = [
  { key: 'mysql', label: 'MySQL', driver: 'com.mysql.cj.jdbc.Driver', port: 3306, urlTemplate: 'jdbc:mysql://{host}:{port}/{db}?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai', available: true, builtIn: false },
  { key: 'postgresql', label: 'PostgreSQL', driver: 'org.postgresql.Driver', port: 5432, urlTemplate: 'jdbc:postgresql://{host}:{port}/{db}', available: true, builtIn: false },
  { key: 'highgo-pg', label: '瀚高 HighGo（PostgreSQL 兼容驱动，推荐）', driver: 'org.postgresql.Driver', port: 5866, urlTemplate: 'jdbc:postgresql://{host}:{port}/{db}', available: true, builtIn: false },
  { key: 'highgo', label: '瀚高 HighGo（原厂驱动）', driver: 'com.highgo.jdbc.Driver', port: 5866, urlTemplate: 'jdbc:highgo://{host}:{port}/{db}', available: false, builtIn: false },
  { key: 'dm', label: '达梦 DM', driver: 'dm.jdbc.driver.DmDriver', port: 5236, urlTemplate: 'jdbc:dm://{host}:{port}/{db}', available: false, builtIn: false },
  { key: 'kingbase', label: '人大金仓 Kingbase', driver: 'com.kingbase8.Driver', port: 54321, urlTemplate: 'jdbc:kingbase8://{host}:{port}/{db}', available: false, builtIn: false },
  { key: 'oracle', label: 'Oracle（SID）', driver: 'oracle.jdbc.OracleDriver', port: 1521, urlTemplate: 'jdbc:oracle:thin:@{host}:{port}:{db}', available: false, builtIn: false },
  { key: 'oracle-service', label: 'Oracle（服务名）', driver: 'oracle.jdbc.OracleDriver', port: 1521, urlTemplate: 'jdbc:oracle:thin:@//{host}:{port}/{db}', available: false, builtIn: false },
  { key: 'sqlserver', label: 'SQL Server', driver: 'com.microsoft.sqlserver.jdbc.SQLServerDriver', port: 1433, urlTemplate: 'jdbc:sqlserver://{host}:{port};DatabaseName={db}', available: false, builtIn: false },
  { key: 'h2', label: 'H2（TCP）', driver: 'org.h2.Driver', port: 9092, urlTemplate: 'jdbc:h2:tcp://{host}:{port}/~/{db}', available: false, builtIn: false },
  { key: 'sqlite', label: 'SQLite', driver: 'org.sqlite.JDBC', port: 0, urlTemplate: 'jdbc:sqlite:{db}', available: false, builtIn: false },
  { key: 'custom', label: '自定义（手动填写驱动与 URL）', driver: '', port: 0, urlTemplate: '', available: true, builtIn: false }
]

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
const dbTypes = ref(FALLBACK_DB_TYPES.slice())
const defaultDs = ref({ available: false })
const showDriverHelp = ref(false)
const urlMode = ref('quick')
const quick = ref(blankQuick())
const toast = ref('')

function blankQuick() {
  return { dbType: '', host: '', port: '', database: '', params: '' }
}

function blankForm() {
  return {
    name: HOST_DS_NAME, type: 'host', method: 'GET', url: '', contentType: 'application/json',
    jsonPath: '', body: '', headers: [], urlParams: [],
    driver: '', username: '', password: '', customDriver: false, bean: '', remark: ''
  }
}

const selectedDbType = computed(() => dbTypes.value.find((t) => t.key === quick.value.dbType) || null)

/** 已就绪的类型排前面，自定义永远放最后 */
const sortedDbTypes = computed(() => {
  const l = dbTypes.value.slice()
  return l.sort((a, b) => {
    if (a.key === 'custom') return 1
    if (b.key === 'custom') return -1
    if (a.available !== b.available) return a.available ? -1 : 1
    return 0
  })
})

const needExternalDriver = computed(() => {
  const t = selectedDbType.value
  return urlMode.value === 'quick' && !!t && t.key !== 'custom' && !t.available
})

/** 按模板拼出 JDBC URL */
function buildUrl() {
  const t = selectedDbType.value
  if (!t || t.key === 'custom' || !t.urlTemplate) return form.value.url || ''
  const host = (quick.value.host || '').trim() || 'localhost'
  const port = (quick.value.port || '').trim() || (t.port ? String(t.port) : '')
  const database = (quick.value.database || '').trim()
  let url = t.urlTemplate
    .replace(/\{host\}/g, host)
    .replace(/\{port\}/g, port)
    .replace(/\{db\}/g, database)
  const extra = (quick.value.params || '').trim().replace(/^[?&;]+/, '')
  if (extra) {
    if (t.urlTemplate.indexOf(';') >= 0) url += ';' + extra
    else url += (url.indexOf('?') >= 0 ? '&' : '?') + extra
  }
  return url
}

const generatedUrl = computed(() => buildUrl())

function syncQuick() {
  if (form.value.type === 'jdbc' && urlMode.value === 'quick') form.value.url = buildUrl()
}

/** 编辑已有数据源时，尽量把已有 URL 反解成快捷字段 */
function parseJdbcUrl(url, driver) {
  if (!url) return null
  const u = String(url)
  let m
  m = u.match(/^jdbc:oracle:thin:@\/\/([^:/]+):(\d+)\/(.+)$/i)
  if (m) return { dbType: 'oracle-service', host: m[1], port: m[2], database: m[3], params: '' }
  m = u.match(/^jdbc:oracle:thin:@([^:/]+):(\d+):(.+)$/i)
  if (m) return { dbType: 'oracle', host: m[1], port: m[2], database: m[3], params: '' }
  m = u.match(/^jdbc:sqlserver:\/\/([^:;]+):(\d+);DatabaseName=([^;]+)(?:;(.+))?$/i)
  if (m) return { dbType: 'sqlserver', host: m[1], port: m[2], database: m[3], params: m[4] || '' }
  m = u.match(/^jdbc:([a-z0-9]+):\/\/([^:/]+):(\d+)\/([^?;]+)(?:[?;](.+))?$/i)
  if (m) {
    const scheme = m[1].toLowerCase()
    const prefix = 'jdbc:' + scheme + '://'
    let t = dbTypes.value.find((x) => x.key !== 'custom' && x.urlTemplate.toLowerCase().indexOf(prefix) === 0)
    if (scheme === 'postgresql' && Number(m[3]) === 5866) {
      t = dbTypes.value.find((x) => x.key === 'highgo-pg') || t
    }
    if (driver && t && t.driver !== driver) {
      const byDriver = dbTypes.value.find((x) => x.driver === driver && x.urlTemplate.toLowerCase().indexOf(prefix) === 0)
      if (byDriver) t = byDriver
    }
    if (t) return { dbType: t.key, host: m[2], port: m[3], database: m[4], params: m[5] || '' }
  }
  return null
}

const filtered = computed(() => {
  let l = list.value
  if (filterType.value === 'host') l = l.filter((d) => d.host)
  else if (filterType.value) l = l.filter((d) => d.type === filterType.value && !d.host)
  if (keyword.value.trim()) {
    const q = keyword.value.trim().toLowerCase()
    l = l.filter((d) => (d.name || '').toLowerCase().includes(q))
  }
  return l
})

function typeLabel(t, ds) {
  if (ds && ds.host) return '默认数据源'
  return { api: 'API', jdbc: 'JDBC', buildin: '内置', spring: 'Bean' }[t] || t || '—'
}
function typeClass(t, ds) {
  if (ds && ds.host) return 'tag-purple'
  return { api: 'tag-blue', jdbc: 'tag-green' }[t] || ''
}
function datasetCount(id) { return datasetCounts.value[id] || 0 }
function endpoint(ds) {
  if (ds.host) return defaultDs.value.url || '项目默认数据源（主库）'
  if (ds.type === 'api') return `${ds.method || 'GET'} ${ds.url || ''}`
  if (ds.type === 'jdbc') return ds.url || ''
  return ds.bean || ds.name || ''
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

function onTypeChange() {
  if (form.value.type === 'host') form.value.name = HOST_DS_NAME
  else if (form.value.name === HOST_DS_NAME) form.value.name = ''
  testResult.value = null
}

function onDbTypeChange() {
  const t = selectedDbType.value
  if (!t) return
  if (t.key === 'custom') { urlMode.value = 'manual'; return }
  form.value.driver = t.driver
  if (t.port) quick.value.port = String(t.port)
  syncQuick()
}

function copyUrl() {
  const text = generatedUrl.value
  if (!text) return
  if (navigator.clipboard && navigator.clipboard.writeText) {
    navigator.clipboard.writeText(text).then(() => notify('✓ 已复制 JDBC URL')).catch(() => notify('复制失败，请手动选择'))
  } else {
    notify('请手动复制上方 URL')
  }
}

watch(urlMode, (mode) => {
  if (mode !== 'quick' || quick.value.dbType || !form.value.url) return
  const parsed = parseJdbcUrl(form.value.url, form.value.driver)
  if (parsed) {
    quick.value = parsed
    const t = dbTypes.value.find((x) => x.key === parsed.dbType)
    if (t) form.value.driver = t.driver
  }
  syncQuick()
})

function openEdit(ds) {
  const base = blankForm()
  editing.value = ds || null
  urlMode.value = 'quick'
  quick.value = blankQuick()
  if (ds) {
    form.value = { ...base, ...ds }
    form.value.headers = (ds.headers || []).map((h) => ({ ...h }))
    form.value.urlParams = (ds.urlParams || []).map((p) => ({ ...p }))
    form.value.type = ds.host ? 'host' : (ds.type || 'api')
    if (ds.host) form.value.name = HOST_DS_NAME
    if (form.value.type === 'jdbc') {
      if (ds.quickParts && ds.quickParts.dbType) {
        quick.value = { ...blankQuick(), ...ds.quickParts }
      } else {
        const parsed = parseJdbcUrl(ds.url, ds.driver)
        if (parsed) quick.value = parsed
        else urlMode.value = 'manual'
      }
    }
  } else {
    form.value = base
  }
  testResult.value = null
  editDialog.value = true
}

/** 组装为后端连接参数 */
function toPayload(f) {
  // 项目默认数据源：按内置数据源名称命中后端注册的宿主主 DataSource
  if (f.type === 'host' || f.host) {
    return { type: 'buildin', name: HOST_DS_NAME, useDefault: true, customDriver: false, sql: f.sql || '' }
  }
  const headerObj = {}
  for (const h of (f.headers || [])) if (h.name?.trim()) headerObj[h.name.trim()] = h.value || ''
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
    customDriver: false, useDefault: false
  }
}

async function testConn(ds) {
  // 弹窗内快捷生成时，测试前先把最新 URL 同步到表单
  if (ds === form.value && ds.type === 'jdbc' && urlMode.value === 'quick') syncQuick()
  testing.value = true
  testResult.value = null
  try {
    const payload = toPayload(ds)
    const call = ds.type === 'api' ? api.apiTest(payload) : api.testDatasource(payload)
    const resp = await call
    const data = typeof resp.data === 'string' ? JSON.parse(resp.data) : resp.data
    testResult.value = data
    if (!data.result && !data.error) testResult.value = { result: false, error: data.errorInfo || '连接失败' }
  } catch (e) { testResult.value = { result: false, error: e.message } }
  finally { testing.value = false }
}

async function save() {
  const f = form.value
  if (f.type === 'host') f.name = HOST_DS_NAME
  else if (!f.name?.trim()) { notify('请输入数据源名称'); return }
  if (f.type === 'api' && !f.url?.trim()) { notify('请输入 API 地址'); return }
  if (f.type === 'jdbc') {
    if (urlMode.value === 'quick') {
      const t = selectedDbType.value
      if (!t || t.key === 'custom') { notify('请选择数据库类型'); return }
      if (!quick.value.host?.trim()) { notify('请填写主机 IP / 域名'); return }
      if (!quick.value.database?.trim()) { notify('请填写数据库名'); return }
      f.driver = t.driver
      syncQuick()
    }
    if (!f.url?.trim() || !f.driver?.trim()) { notify('请填写 JDBC URL 和驱动类名'); return }
  }
  saving.value = true
  try {
    const item = { ...f }
    item.updateTime = nowText()
    item.customDriver = false
    if (f.type === 'host') {
      // 存成内置数据源 + 固定名称：数据集侧与报表运行时按名称命中宿主主 DataSource
      item.type = 'buildin'
      item.name = HOST_DS_NAME
      item.host = true
      item.driver = ''
      item.url = ''
      item.username = ''
      item.password = ''
      item.bean = ''
      delete item.quickParts
    } else {
      // 通过「内置数据源」下拉选中同名默认数据源时，也标记为默认数据源
      item.host = f.type === 'buildin' && f.name === HOST_DS_NAME
      if (f.type === 'jdbc' && urlMode.value === 'quick') item.quickParts = { ...quick.value }
      else delete item.quickParts
    }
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
    const [b, d, dir] = await Promise.all([api.buildinNames(), api.drivers(), api.driverDir()])
    buildinNames.value = b.data || []
    drivers.value = d.data || []
    driverDirPath.value = dir.data?.path || ''
  } catch (e) { /* 旧后端可能没有这些接口，忽略 */ }
  try {
    const types = await api.dbTypes()
    if (Array.isArray(types.data) && types.data.length) dbTypes.value = types.data
  } catch (e) { /* 使用前端兜底元数据 */ }
  try {
    defaultDs.value = (await api.defaultDatasource()).data || { available: false }
  } catch (e) { defaultDs.value = { available: false } }
})
</script>
