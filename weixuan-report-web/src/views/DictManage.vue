<template>
  <div class="mgmt-page">
    <div class="page-heading">
      <h1>字典配置</h1>
      <p>密级、保密期限、保管期限按字典显示。可以本地维护，也可以读取数据库里的类型表和值表。</p>
    </div>

    <div class="mgmt-body">
      <div v-if="external" class="tpl-hint dict-banner">
        已检测到外部字典实现。报表预览会优先使用外部系统返回的字典；外部系统未接管的字典，仍按本页配置转换。
      </div>

      <div class="dict-stack">
        <section v-for="dict in dicts" :key="dict.id" class="mgmt-panel">
          <div class="dict-card-head">
            <h2>{{ dict.name }}</h2>
            <span class="dict-field">{{ dict.id }}</span>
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
              <button v-if="dict.source === 'table'" class="hp-btn" @click="loadTypes(dict)" :disabled="testingId === dict.id">读取类型</button>
              <button v-if="dict.source === 'table'" class="hp-btn" @click="test(dict)" :disabled="testingId === dict.id">
                {{ testingId === dict.id ? '读取中…' : '测试读取' }}
              </button>
              <div class="hp-toolbar-spacer"></div>
              <button class="hp-btn primary" @click="save(dict)" :disabled="savingId === dict.id">
                {{ savingId === dict.id ? '保存中…' : '保存' }}
              </button>
            </div>
          </div>
        </section>
      </div>

      <div class="tpl-hint dict-footnote">
        文件目录、卷内目录、盒内目录、备考表、脊背签、面签里的这三个字段都会按这里转换。
        字典是类型表加值表时，类型编码写在值表的类型列上，例如类型表 <b>sys_dict_type</b>、值表 <b>sys_dict_data</b>。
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

function addItem(dict) {
  dict.items.push({ code: '', label: '' })
}

function removeItem(dict, index) {
  dict.items.splice(index, 1)
}

async function save(dict) {
  savingId.value = dict.id
  try {
    const resp = await api.saveDict(payload(dict))
    const data = resp.data || {}
    if (data.error) {
      notify('保存失败：' + data.error)
      return
    }
    const index = dicts.value.findIndex((item) => item.id === dict.id)
    if (index >= 0) dicts.value[index] = normalize(data)
    tests.value = { ...tests.value, [dict.id]: null }
    notify('✓ 已保存「' + dict.name + '」')
  } catch (e) {
    notify('保存失败：' + (e.message || e))
  } finally {
    savingId.value = ''
  }
}

async function loadTypes(dict) {
  testingId.value = dict.id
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
  testingId.value = dict.id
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
