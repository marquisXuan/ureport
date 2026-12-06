<template>
  <div class="mgmt-page">
    <div class="page-heading">
      <h1>字典配置</h1>
      <p>一本字典对应数据里的一个字段。密级、保密期限、保管期限是预置的，归档状态这类再点「新增字典」。</p>
    </div>

    <div class="mgmt-body">
      <div v-if="external" class="tpl-hint dict-banner">
        已检测到外部字典实现。报表预览会优先使用外部系统返回的字典；外部系统未接管的字典，仍按本页配置转换。
      </div>

      <div class="dict-toolbar">
        <button class="hp-btn primary" @click="startCreate" :disabled="hasDraft">＋ 新增字典</button>
      </div>

      <div class="dict-stack">
        <section v-for="dict in dicts" :key="dict._draft ? 'draft' : dict.id" class="mgmt-panel">
          <div class="dict-card-head">
            <template v-if="dict._draft">
              <input v-model="dict.name" class="dict-name-input" placeholder="名称，如归档状态" />
              <input v-model="dict.id" class="code-input dict-code-input" placeholder="编码，如 archiveStatus" />
            </template>
            <template v-else>
              <h2>{{ dict.name }}</h2>
              <span class="dict-field">{{ dict.id }}<template v-if="dict.builtin"> · 预置</template></span>
            </template>
          </div>
          <p class="dict-desc">
            {{ dict.description }}
            <template v-if="dict.updateTime">最近保存 {{ dict.updateTime }}</template>
          </p>

          <div class="dict-card-body">
            <div class="type-radio-group dict-source">
              <label :class="{ active: dict.source === 'local' }">
                <input type="radio" value="local" v-model="dict.source" /> 本地维护
              </label>
              <label :class="{ active: dict.source === 'table' }">
                <input type="radio" value="table" v-model="dict.source" /> 字典表
              </label>
            </div>

            <template v-if="dict.source === 'local'">
              <table class="dict-items">
                <thead>
                  <tr><th>编码</th><th>名称</th><th></th></tr>
                </thead>
                <tbody>
                  <tr v-for="(row, index) in dict.items" :key="index">
                    <td><input v-model="row.code" placeholder="编码" /></td>
                    <td><input v-model="row.label" placeholder="名称" /></td>
                    <td><button class="hp-link danger" @click="removeItem(dict, index)">删除</button></td>
                  </tr>
                  <tr v-if="!dict.items.length">
                    <td colspan="3" class="empty-row">还没有条目。报表里对不上的编码会原样显示。</td>
                  </tr>
                </tbody>
              </table>
              <div class="dict-actions">
                <button class="hp-btn" @click="addItem(dict)">＋ 添加条目</button>
              </div>
            </template>

            <template v-else>
              <div class="form-grid">
                <div class="prop-field span-2">
                  <label>数据源 <span class="label-tip">留空则使用项目默认数据源，也就是宿主主库</span></label>
                  <select v-model="dict.datasourceId">
                    <option value="">项目默认数据源</option>
                    <option v-for="item in dbDatasources" :key="item.id" :value="item.id">{{ item.name }}</option>
                  </select>
                </div>
                <div class="prop-field">
                  <label>类型表</label>
                  <input v-model="dict.typeTable" class="code-input" placeholder="sys_dict_type" />
                </div>
                <div class="prop-field">
                  <label>类型编码列</label>
                  <input v-model="dict.typeCodeColumn" class="code-input" placeholder="dict_type" />
                </div>
                <div class="prop-field span-2">
                  <label>类型名称列 <span class="label-tip">只用于下面的下拉显示，取值不用它</span></label>
                  <input v-model="dict.typeNameColumn" class="code-input" placeholder="dict_name" />
                </div>
                <div class="prop-field span-2">
                  <label>字典类型</label>
                  <select v-if="(typeOptions[dict.id] || []).length" v-model="dict.typeCode">
                    <option value="">请选择类型</option>
                    <option v-for="item in typeOptions[dict.id]" :key="item.code" :value="item.code">
                      {{ item.label }}（{{ item.code }}）
                    </option>
                  </select>
                  <input v-model="dict.typeCode" class="code-input" placeholder="类型编码，如 arc_secret_level" />
                </div>
                <div class="prop-field">
                  <label>值表</label>
                  <input v-model="dict.valueTable" class="code-input" placeholder="sys_dict_data" />
                </div>
                <div class="prop-field">
                  <label>值表类型列 <span class="label-tip">和类型表的类型编码对应</span></label>
                  <input v-model="dict.valueTypeColumn" class="code-input" placeholder="dict_type" />
                </div>
                <div class="prop-field">
                  <label>编码列</label>
                  <input v-model="dict.codeColumn" class="code-input" placeholder="dict_value" />
                </div>
                <div class="prop-field">
                  <label>名称列</label>
                  <input v-model="dict.labelColumn" class="code-input" placeholder="dict_label" />
                </div>
              </div>
              <p class="dict-api-note">类型表列出有哪些字典，值表按类型编码取出编码和名称。没有单独的类型表时，类型表可以不填，直接写类型编码。表读不到时，仍使用已经保存的本地条目。</p>
            </template>

            <div v-if="tests[dict.id]" class="test-result" :class="tests[dict.id].ok ? 'ok' : 'err'">
              <div>{{ tests[dict.id].msg }}</div>
              <table v-if="tests[dict.id].rows?.length" class="dict-items dict-preview">
                <thead><tr><th>编码</th><th>名称</th></tr></thead>
                <tbody>
                  <tr v-for="(row, index) in tests[dict.id].rows" :key="index">
                    <td>{{ row.code }}</td>
                    <td>{{ row.label }}</td>
                  </tr>
                </tbody>
              </table>
            </div>

            <div class="dict-actions dict-foot">
              <button v-if="dict._draft" class="hp-link" @click="cancelDraft">取消</button>
              <button v-else-if="!dict.builtin" class="hp-link danger" @click="removeDict(dict)">删除字典</button>
              <button v-if="dict.source === 'table'" class="hp-btn" @click="loadTypes(dict)" :disabled="testingId === cardKey(dict)">读取类型</button>
              <button v-if="dict.source === 'table'" class="hp-btn" @click="test(dict)" :disabled="testingId === cardKey(dict)">
                {{ testingId === cardKey(dict) ? '读取中…' : '测试读取' }}
              </button>
              <div class="hp-toolbar-spacer"></div>
              <button class="hp-btn primary" @click="save(dict)" :disabled="savingId === cardKey(dict)">
                {{ savingId === cardKey(dict) ? '保存中…' : '保存' }}
              </button>
            </div>
          </div>
        </section>
      </div>

      <div class="tpl-hint dict-footnote">
        字典编码要和数据里的字段名一致。预置的密级是 <b>secrecyLevel</b>，新增「归档状态」时编码就填数据里的字段名。
        选「字典表」时，类型表和值表仍按类型编码取值，例如 <b>sys_dict_type</b>、<b>sys_dict_data</b>。
      </div>
    </div>

    <div v-if="toast" class="toast">{{ toast }}</div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'

const dicts = ref([])
const datasources = ref([])
const external = ref(false)
const savingId = ref('')
const testingId = ref('')
const tests = ref({})
const typeOptions = ref({})
const toast = ref('')

const dbDatasources = computed(() => datasources.value.filter((item) => item.type !== 'api'))
const hasDraft = computed(() => dicts.value.some((item) => item._draft))

function normalize(item) {
  const items = Array.isArray(item.items)
    ? item.items.map((row) => ({
      code: row?.code == null ? '' : String(row.code),
      label: row?.label == null ? '' : String(row.label)
    }))
    : []
  return {
    id: item.id,
    name: item.name || '',
    description: item.description || '',
    builtin: !!item.builtin,
    source: item.source === 'table' ? 'table' : 'local',
    items,
    datasourceId: item.datasourceId || '',
    typeTable: item.typeTable || '',
    typeCodeColumn: item.typeCodeColumn || '',
    typeNameColumn: item.typeNameColumn || '',
    typeCode: item.typeCode || '',
    valueTable: item.valueTable || '',
    valueTypeColumn: item.valueTypeColumn || '',
    codeColumn: item.codeColumn || '',
    labelColumn: item.labelColumn || '',
    updateTime: item.updateTime || ''
  }
}

function payload(dict) {
  const table = dict.source === 'table'
  return {
    id: dict.id,
    name: dict.name,
    source: dict.source,
    items: (dict.items || []).map((row) => ({
      code: String(row.code ?? '').trim(),
      label: String(row.label ?? '').trim()
    })),
    datasourceId: table ? (dict.datasourceId || '') : '',
    typeTable: table ? (dict.typeTable || '') : '',
    typeCodeColumn: table ? (dict.typeCodeColumn || '') : '',
    typeNameColumn: table ? (dict.typeNameColumn || '') : '',
    typeCode: table ? (dict.typeCode || '') : '',
    valueTable: table ? (dict.valueTable || '') : '',
    valueTypeColumn: table ? (dict.valueTypeColumn || '') : '',
    codeColumn: table ? (dict.codeColumn || '') : '',
    labelColumn: table ? (dict.labelColumn || '') : ''
  }
}

async function loadAll() {
  try {
    const [dictResp, dsResp] = await Promise.all([
      api.listDicts(),
      api.listDatasources()
    ])
    const data = dictResp.data || {}
    external.value = !!data.external
    dicts.value = (data.items || []).map(normalize)
    datasources.value = dsResp.data || []
  } catch (e) {
    notify('加载失败：' + (e.message || e))
  }
}

function cardKey(dict) {
  return dict._draft ? 'draft' : dict.id
}

function startCreate() {
  if (hasDraft.value) return
  dicts.value.push({
    id: '',
    name: '',
    _draft: true,
    builtin: false,
    description: '数据里与这个编码同名的字段，会按这里的条目换成名称。',
    source: 'local',
    items: [],
    datasourceId: '',
    typeTable: '',
    typeCodeColumn: '',
    typeNameColumn: '',
    typeCode: '',
    valueTable: '',
    valueTypeColumn: '',
    codeColumn: '',
    labelColumn: ''
  })
}

function cancelDraft() {
  dicts.value = dicts.value.filter((item) => !item._draft)
}

function addItem(dict) {
  dict.items.push({ code: '', label: '' })
}

function removeItem(dict, index) {
  dict.items.splice(index, 1)
}

async function save(dict) {
  savingId.value = cardKey(dict)
  try {
    const resp = await api.saveDict(payload(dict))
    const data = resp.data || {}
    if (data.error) {
      notify('保存失败：' + data.error)
      return
    }
    if (dict._draft) {
      await loadAll()
    } else {
      const index = dicts.value.findIndex((item) => item.id === dict.id)
      if (index >= 0) dicts.value[index] = normalize(data)
    }
    tests.value = { ...tests.value, [dict.id]: null }
    notify('✓ 已保存「' + dict.name + '」')
  } catch (e) {
    notify('保存失败：' + (e.message || e))
  } finally {
    savingId.value = ''
  }
}

async function removeDict(dict) {
  if (!window.confirm('删除字典「' + (dict.name || dict.id) + '」？报表里这个字段会恢复成原始编码。')) return
  try {
    const resp = await api.deleteDict(dict.id)
    const data = resp.data || {}
    if (data.error) {
      notify('删除失败：' + data.error)
      return
    }
    dicts.value = (data.items || []).map(normalize)
    notify('✓ 已删除「' + (dict.name || dict.id) + '」')
  } catch (e) {
    notify('删除失败：' + (e.message || e))
  }
}

async function loadTypes(dict) {
  testingId.value = cardKey(dict)
  try {
    const resp = await api.listDictTypes(payload(dict))
    const data = resp.data || {}
    if (data.error) {
      tests.value = { ...tests.value, [dict.id]: { ok: false, msg: '读取类型失败：' + data.error, rows: [] } }
      return
    }
    const rows = data.items || []
    typeOptions.value = { ...typeOptions.value, [dict.id]: rows }
    tests.value = {
      ...tests.value,
      [dict.id]: { ok: true, msg: `✓ 读到 ${rows.length} 个字典类型`, rows: rows.slice(0, 20) }
    }
  } catch (e) {
    tests.value = { ...tests.value, [dict.id]: { ok: false, msg: '读取类型失败：' + (e.message || e), rows: [] } }
  } finally {
    testingId.value = ''
  }
}

async function test(dict) {
  testingId.value = cardKey(dict)
  try {
    const resp = await api.testDict(payload(dict))
    const data = resp.data || {}
    if (data.error) {
      tests.value = { ...tests.value, [dict.id]: { ok: false, msg: '读取失败：' + data.error, rows: [] } }
      return
    }
    const rows = data.items || []
    const shown = rows.slice(0, 20)
    const extra = rows.length > shown.length ? `，仅显示前 ${shown.length} 条` : ''
    tests.value = {
      ...tests.value,
      [dict.id]: { ok: true, msg: `✓ 读到 ${data.total ?? rows.length} 条${extra}`, rows: shown }
    }
  } catch (e) {
    tests.value = { ...tests.value, [dict.id]: { ok: false, msg: '读取失败：' + (e.message || e), rows: [] } }
  } finally {
    testingId.value = ''
  }
}

let toastTimer = null
function notify(msg) {
  toast.value = msg
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { toast.value = '' }, 3200)
}

onMounted(loadAll)
</script>
