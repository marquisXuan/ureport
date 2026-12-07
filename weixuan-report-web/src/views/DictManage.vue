<template>
  <div class="mgmt-page dict-page">
    <div class="page-heading">
      <h1>字典配置</h1>
      <p>左边选字典。关联用来指定这本字典是哪一个类型；右侧才是报表上真正显示的编码和名称，在「关系配置」里指定从哪张表取值。值表可以和类型是同一张表，也可以是另一张表。</p>
    </div>

    <div class="dict-split">
      <section class="mgmt-panel dict-pane">
        <div class="dict-pane-head">字典</div>
        <div class="mgmt-toolbar dict-toolbar">
          <div class="hp-search">
            <input v-model="keyword" placeholder="字典名称或编码" />
          </div>
          <button v-if="keyword" class="hp-btn small" @click="keyword = ''">重置</button>
          <div class="hp-toolbar-spacer"></div>
          <button class="hp-btn small primary" @click="openCreateDict">新增</button>
          <button class="hp-btn small success" :disabled="!selected" @click="openEditDict()">修改</button>
          <button class="hp-btn small danger" :disabled="!selected || selected.builtin" @click="removeDict()">删除</button>
          <button class="hp-btn small" @click="loadAll()">刷新</button>
        </div>
        <div class="dict-table-scroll">
          <table class="hp-table dict-table">
            <thead>
              <tr>
                <th class="col-no">序号</th>
                <th>名称</th>
                <th>编码</th>
                <th class="col-count">条目</th>
                <th>更新时间</th>
                <th class="hp-col-ops">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="(dict, index) in filtered"
                :key="dict.id"
                :class="{ active: dict.id === selectedId }"
                @click="selectDict(dict)"
              >
                <td class="col-no">{{ index + 1 }}</td>
                <td>
                  <b>{{ dict.name }}</b>
                  <span v-if="dict.builtin" class="hp-type-tag">预置</span>
                  <span v-if="typeTag(dict)" class="hp-type-tag dict-link-tag">{{ typeTag(dict) }}</span>
                </td>
                <td class="mono-cell">{{ dict.id }}</td>
                <td class="col-count">{{ itemCount(dict) }}</td>
                <td>{{ dict.updateTime || '—' }}</td>
                <td class="hp-col-ops" @click.stop>
                  <button class="hp-link" @click="openEditDict(dict)">修改</button>
                  <button class="hp-link" @click="openLink(dict)">关联</button>
                  <button v-if="!dict.builtin" class="hp-link danger" @click="removeDict(dict)">删除</button>
                </td>
              </tr>
              <tr v-if="!filtered.length">
                <td colspan="6" class="hp-table-empty">没有匹配的字典</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <section class="mgmt-panel dict-pane">
        <div class="dict-pane-head">
          <span>字典条目</span>
          <span v-if="selected" class="dict-current">{{ selected.name }}</span>
          <span v-if="selected" class="mono-cell">{{ selected.id }}</span>
          <span v-if="linked" class="dict-current dict-link-tag">来自 {{ selected.valueTable }}<template v-if="selected.valueTypeColumn && selected.typeCode"> · {{ selected.valueTypeColumn }} = {{ selected.typeCode }}</template></span>
          <span v-else-if="typeBound" class="dict-current dict-link-tag">待配置取值</span>
        </div>
        <div class="mgmt-toolbar dict-toolbar">
          <div class="hp-search">
            <input v-model="itemKeyword" placeholder="编码或名称" :disabled="!selected" />
          </div>
          <button v-if="itemKeyword" class="hp-btn small" @click="itemKeyword = ''">重置</button>
          <div class="hp-toolbar-spacer"></div>
          <button class="hp-btn small" :disabled="!selected" @click="openRelation()">关系配置</button>
          <button class="hp-btn small primary" :disabled="!selected || linked" @click="openItem()">新增</button>
          <button class="hp-btn small success" :disabled="linked || checkedItems.length !== 1" @click="openItem(checkedItems[0])">修改</button>
          <button class="hp-btn small danger" :disabled="linked || !checkedItems.length" @click="removeItems(checkedItems)">删除</button>
        </div>
        <div class="dict-table-scroll">
          <table class="hp-table dict-table">
            <thead>
              <tr>
                <th class="col-check">
                  <input type="checkbox" :checked="allChecked" :disabled="!filteredItems.length" @change="toggleAll" />
                </th>
                <th class="col-no">序号</th>
                <th>编码</th>
                <th>名称</th>
                <th class="hp-col-ops">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(row, index) in filteredItems" :key="row.code" :class="{ active: checkedCodes.includes(row.code) }">
                <td class="col-check">
                  <input type="checkbox" :checked="checkedCodes.includes(row.code)" @change="toggleOne(row.code, $event)" />
                </td>
                <td class="col-no">{{ index + 1 }}</td>
                <td class="mono-cell">{{ row.code }}</td>
                <td>{{ row.label }}</td>
                <td class="hp-col-ops">
                  <template v-if="!linked">
                    <button class="hp-link" @click="openItem(row)">修改</button>
                    <button class="hp-link danger" @click="removeItems([row])">删除</button>
                  </template>
                  <span v-else class="link-readonly">来自关联</span>
                </td>
              </tr>
              <tr v-if="!selected">
                <td colspan="5" class="hp-table-empty">先在左侧选择一个字典</td>
              </tr>
              <tr v-else-if="!filteredItems.length">
                <td colspan="5" class="hp-table-empty">{{ itemEmptyText }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </div>

    <div v-if="dictEditor" class="hp-modal-mask" @click.self="dictEditor = null">
      <div class="hp-modal">
        <div class="hp-modal-head">
          <span>{{ dictEditor.creating ? '新增字典' : '修改字典' }}</span>
          <button class="hp-modal-x" @click="dictEditor = null">×</button>
        </div>
        <div class="hp-modal-body">
          <div class="prop-field">
            <label>名称 <em>*</em></label>
            <input v-model="dictEditor.name" placeholder="如归档状态" />
          </div>
          <div class="prop-field hp-label-gap">
            <label>编码 <em>*</em></label>
            <input v-model="dictEditor.id" class="code-input" placeholder="如 archiveStatus" :disabled="!dictEditor.creating" />
          </div>
          <p class="hp-modal-tip">编码是这本字典自己的标识。设计器字段里选中这本字典后，数据里的编码会换成右侧条目的名称。没单独指定的字段，只有名字和这个编码一样才会替换。</p>
        </div>
        <div class="hp-modal-foot">
          <button class="hp-btn" @click="dictEditor = null">取消</button>
          <button class="hp-btn primary" :disabled="saving" @click="saveDict">{{ saving ? '保存中…' : '确定' }}</button>
        </div>
      </div>
    </div>

    <div v-if="itemEditor" class="hp-modal-mask" @click.self="itemEditor = null">
      <div class="hp-modal">
        <div class="hp-modal-head">
          <span>{{ itemEditor.creating ? '新增条目' : '修改条目' }}</span>
          <button class="hp-modal-x" @click="itemEditor = null">×</button>
        </div>
        <div class="hp-modal-body">
          <div class="prop-field">
            <label>编码 <em>*</em></label>
            <input v-model="itemEditor.code" class="code-input" placeholder="数据里的原始编码" />
          </div>
          <div class="prop-field hp-label-gap">
            <label>名称 <em>*</em></label>
            <input v-model="itemEditor.label" placeholder="报表上显示的名称" />
          </div>
        </div>
        <div class="hp-modal-foot">
          <button class="hp-btn" @click="itemEditor = null">取消</button>
          <button class="hp-btn primary" :disabled="saving" @click="saveItem">{{ saving ? '保存中…' : '确定' }}</button>
        </div>
      </div>
    </div>

    <div v-if="linkEditor" class="hp-modal-mask" @click.self="linkEditor = null">
      <div class="hp-modal dict-link-modal">
        <div class="hp-modal-head">
          <span>{{ linkEditor.purpose === 'relation' ? '取值关系「' + linkEditor.name + '」' : '关联「' + linkEditor.name + '」' }}</span>
          <button class="hp-modal-x" @click="linkEditor = null">×</button>
        </div>
        <div class="hp-modal-body">
          <div class="prop-field link-source">
            <label>数据源</label>
            <select :value="linkEditor.datasourceId" @change="changeLinkSource($event.target.value)">
              <option v-for="source in linkEditor.sources" :key="source.id" :value="source.id">{{ source.name }}</option>
            </select>
          </div>
          <div class="link-split">
            <section class="link-pane">
              <div class="link-pane-title">表名</div>
              <div class="link-pane-search">
                <input v-model="linkEditor.tableKeyword" placeholder="搜索表名" />
              </div>
              <div class="link-list">
                <p v-if="linkEditor.loadingTables" class="link-empty">正在读取表名…</p>
                <p v-else-if="linkEditor.tableError" class="link-empty">{{ linkEditor.tableError }}</p>
                <p v-else-if="!filteredTables.length" class="link-empty">没有可选择的表</p>
                <button
                  v-for="table in filteredTables"
                  :key="table.name"
                  type="button"
                  class="link-row"
                  :class="{ active: linkEditor.table === table.name }"
                  @click="chooseTable(table.name)"
                >
                  <b>{{ table.name }}</b>
                  <small v-if="isView(table.type)">视图</small>
                </button>
              </div>
            </section>
            <section class="link-pane">
              <div class="link-pane-title">数据</div>
              <div v-if="linkEditor.table" class="link-cols">
                <div>
                  <label>编码列</label>
                  <select v-model="linkEditor.codeColumn" @change="loadLinkData()">
                    <option v-for="column in linkEditor.columns" :key="'c-' + column" :value="column">{{ column }}</option>
                  </select>
                </div>
                <div>
                  <label>名称列</label>
                  <select v-model="linkEditor.labelColumn" @change="loadLinkData()">
                    <option v-for="column in linkEditor.columns" :key="'l-' + column" :value="column">{{ column }}</option>
                  </select>
                </div>
                <div>
                  <label>区分列</label>
                  <select v-model="linkEditor.filterColumn" @change="onFilterChange()">
                    <option value="">不区分</option>
                    <option v-for="column in linkEditor.columns" :key="'f-' + column" :value="column">{{ column }}</option>
                  </select>
                </div>
              </div>
              <div class="link-pane-search" v-if="linkEditor.table">
                <input v-model="linkEditor.dataKeyword" placeholder="搜索数据" />
              </div>
              <div class="link-list">
                <p v-if="!linkEditor.table" class="link-empty">先选择左边的表名</p>
                <p v-else-if="linkEditor.loadingData" class="link-empty">正在读取数据…</p>
                <p v-else-if="linkEditor.dataError" class="link-empty">{{ linkEditor.dataError }}</p>
                <template v-else>
                  <button type="button" class="link-row" :class="{ active: linkEditor.dataPick === 'all' }" @click="linkEditor.dataPick = 'all'">
                    <b>全部数据</b>
                    <small>使用这张表里的编码和名称</small>
                  </button>
                  <button
                    v-for="group in filteredGroups"
                    :key="group.value"
                    type="button"
                    class="link-row"
                    :class="{ active: linkEditor.dataPick === 'group:' + group.value }"
                    @click="linkEditor.dataPick = 'group:' + group.value"
                  >
                    <b>{{ group.label }}</b>
                    <small>
                      <span v-if="group.hint">{{ group.hint }}</span>
                      <span v-if="group.sample"> · {{ group.sample }}</span>
                      <span v-if="group.count"> · {{ group.count }} 条</span>
                    </small>
                  </button>
                  <button
                    v-if="linkEditor.rows.length"
                    type="button"
                    class="link-row"
                    :class="{ active: linkEditor.dataPick === 'rows' }"
                    @click="linkEditor.dataPick = 'rows'"
                  >
                    <b>勾选部分数据</b>
                    <small>只关联勾选的行，别的字典仍可以选这张表</small>
                  </button>
                  <div v-if="linkEditor.dataPick === 'rows'" class="link-checks">
                    <div class="link-check-tools">
                      <button type="button" class="hp-link" @click="checkVisibleRows(true)">全选</button>
                      <button type="button" class="hp-link" @click="checkVisibleRows(false)">清空</button>
                    </div>
                    <label v-for="row in filteredRows" :key="row.code" class="link-check">
                      <input type="checkbox" :checked="linkEditor.checkedCodes.includes(row.code)" @change="toggleLinkCode(row.code, $event)" />
                      <span class="mono-cell">{{ row.code }}</span>
                      <span>{{ row.label }}</span>
                    </label>
                    <p v-if="!filteredRows.length" class="link-empty">没有可勾选的数据</p>
                  </div>
                  <p v-if="linkEditor.truncated" class="link-note">这张表较大，这里只显示前一部分。可以用区分列把同一张表里的字典分开。</p>
                </template>
              </div>
            </section>
          </div>
          <p v-if="linkEditor.error" class="link-error">{{ linkEditor.error }}</p>
          <p v-if="linkEditor.purpose === 'relation'" class="hp-modal-tip">这里决定报表上显示的编码和名称。值表可以和左侧关联的类型是同一张表，也可以是另一张表。关联列要能对上左侧选中的数据，例如 dict_type = sys_user_secret。</p>
          <p v-else class="hp-modal-tip">表名和数据都要选。类型表只确定是哪一本字典；真正替换报表的编码和名称，在右侧「关系配置」里指定。同一张表里已经有多条显示值时，选中后会直接出现在右侧。</p>
        </div>
        <div class="hp-modal-foot">
          <button v-if="linkEditor.wasLinked" class="hp-btn danger" :disabled="saving" @click="unlinkDict">解除关联</button>
          <div class="hp-toolbar-spacer"></div>
          <button class="hp-btn" @click="linkEditor = null">取消</button>
          <button class="hp-btn primary" :disabled="saving" @click="saveLink">{{ saving ? '保存中…' : '确定' }}</button>
        </div>
      </div>
    </div>

    <div v-if="toast" class="toast">{{ toast }}</div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'

const dicts = ref([])
const keyword = ref('')
const itemKeyword = ref('')
const selectedId = ref('')
const checkedCodes = ref([])
const dictEditor = ref(null)
const itemEditor = ref(null)
const linkEditor = ref(null)
const liveItems = ref([])
const liveState = ref('')
const liveError = ref('')
const saving = ref(false)
const toast = ref('')

const filtered = computed(() => {
  const text = keyword.value.trim().toLowerCase()
  if (!text) return dicts.value
  return dicts.value.filter((item) =>
    (item.name || '').toLowerCase().includes(text) || (item.id || '').toLowerCase().includes(text)
  )
})

const selected = computed(() => dicts.value.find((item) => item.id === selectedId.value) || null)
const linked = computed(() => valueLinked(selected.value))
const typeBound = computed(() => {
  const dict = selected.value
  if (!dict) return false
  return !!(dict.typeTable || dict.typeCode || dict.typeName || isTypeTableName(dict.valueTable))
})

const displayItems = computed(() => {
  const dict = selected.value
  if (!dict) return []
  if (valueLinked(dict)) {
    if (liveState.value === 'ok') return liveItems.value
    return dict.items
  }
  if (dict.source === 'table' && isTypeTableName(dict.valueTable)) return []
  return dict.items
})

const filteredItems = computed(() => {
  const text = itemKeyword.value.trim().toLowerCase()
  if (!text) return displayItems.value
  return displayItems.value.filter((row) =>
    row.code.toLowerCase().includes(text) || row.label.toLowerCase().includes(text)
  )
})

const itemEmptyText = computed(() => {
  if (itemKeyword.value.trim()) return '没有匹配的条目'
  if (linked.value && liveState.value === 'loading') return '正在读取显示值…'
  if (linked.value && liveState.value === 'error') return liveError.value || '取值表暂时读不到'
  if (linked.value) return '取值表里没有数据'
  if (typeBound.value) {
    const hint = typeHint(selected.value)
    return hint
      ? '已关联类型「' + hint + '」。点「关系配置」，指定报表上的编码和名称从哪张表来。'
      : '点「关系配置」，指定报表上的编码和名称从哪张表来。'
  }
  return '还没有条目，点「新增」添加，或点「关系配置」从表里取值'
})

const filteredTables = computed(() => {
  const form = linkEditor.value
  if (!form) return []
  const text = (form.tableKeyword || '').trim().toLowerCase()
  const tables = form.tables || []
  if (!text) return tables
  return tables.filter((table) => (table.name || '').toLowerCase().includes(text))
})

const filteredGroups = computed(() => {
  const form = linkEditor.value
  if (!form) return []
  const text = (form.dataKeyword || '').trim().toLowerCase()
  const groups = form.groups || []
  if (!text) return groups
  return groups.filter((group) =>
    String(group.label || '').toLowerCase().includes(text)
    || String(group.hint || '').toLowerCase().includes(text)
    || String(group.sample || '').toLowerCase().includes(text)
    || String(group.value || '').toLowerCase().includes(text)
  )
})

const filteredRows = computed(() => {
  const form = linkEditor.value
  if (!form) return []
  const text = (form.dataKeyword || '').trim().toLowerCase()
  const seen = new Set()
  const rows = []
  for (const row of form.rows || []) {
    if (!row || !row.code || seen.has(row.code)) continue
    seen.add(row.code)
    if (text && !row.code.toLowerCase().includes(text) && !String(row.label || '').toLowerCase().includes(text)) continue
    rows.push(row)
  }
  return rows
})

const checkedItems = computed(() =>
  filteredItems.value.filter((row) => checkedCodes.value.includes(row.code))
)

const allChecked = computed(() =>
  filteredItems.value.length > 0 && filteredItems.value.every((row) => checkedCodes.value.includes(row.code))
)

function normalize(item) {
  const items = Array.isArray(item.items)
    ? item.items.map((row) => ({
      code: row?.code == null ? '' : String(row.code),
      label: row?.label == null ? '' : String(row.label)
    })).filter((row) => row.code || row.label)
    : []
  return {
    id: item.id,
    name: item.name || '',
    builtin: !!item.builtin,
    items,
    updateTime: item.updateTime || '',
    source: item.source || 'local',
    datasourceId: textOf(item.datasourceId),
    valueTable: textOf(item.valueTable),
    codeColumn: textOf(item.codeColumn),
    labelColumn: textOf(item.labelColumn),
    valueTypeColumn: textOf(item.valueTypeColumn),
    typeCode: textOf(item.typeCode),
    linkKind: textOf(item.linkKind),
    linkCodes: Array.isArray(item.linkCodes) ? item.linkCodes.map((code) => String(code)) : [],
    typeTable: textOf(item.typeTable),
    typeCodeColumn: textOf(item.typeCodeColumn),
    typeNameColumn: textOf(item.typeNameColumn),
    typeName: textOf(item.typeName),
    relationSet: item.relationSet === true || item.relationSet === 'true',
    datasetId: textOf(item.datasetId),
    url: textOf(item.url),
    method: textOf(item.method),
    contentType: textOf(item.contentType),
    body: textOf(item.body),
    jsonPath: textOf(item.jsonPath),
    codeField: textOf(item.codeField),
    labelField: textOf(item.labelField),
    headers: item.headers
  }
}

function textOf(value) {
  return value == null ? '' : String(value)
}

function isView(type) {
  return !!type && String(type).toUpperCase().indexOf('VIEW') >= 0
}

function isTypeTableName(name) {
  const text = String(name || '').trim().toLowerCase()
  const leaf = text.slice(text.lastIndexOf('.') + 1)
  return leaf.endsWith('_type') || leaf.endsWith('_dict_type') || leaf.indexOf('dict_type') >= 0
}

function valueLinked(dict) {
  if (!dict || dict.source !== 'table' || !dict.valueTable) return false
  if (dict.relationSet) return true
  return !isTypeTableName(dict.valueTable)
}

function boundTypeCode(dict) {
  if (!dict) return ''
  if (dict.typeCode) return dict.typeCode
  if (isTypeTableName(dict.valueTable) && dict.items.length === 1) return dict.items[0].code
  return ''
}

function boundTypeName(dict) {
  if (!dict) return ''
  if (dict.typeName) return dict.typeName
  if (isTypeTableName(dict.valueTable) && dict.items.length === 1) return dict.items[0].label
  return ''
}

function boundTypeTable(dict) {
  if (!dict) return ''
  if (dict.typeTable) return dict.typeTable
  if (isTypeTableName(dict.valueTable)) return dict.valueTable
  return ''
}

function typeHint(dict) {
  const name = boundTypeName(dict)
  const code = boundTypeCode(dict)
  if (name && code) return name + '（' + code + '）'
  return name || code
}

function typeTag(dict) {
  return boundTypeTable(dict) || (valueLinked(dict) ? dict.valueTable : '')
}

function suggestDataTableName(typeTable) {
  if (!typeTable) return ''
  return typeTable.replace(/type$/i, (token) => (token[0] === 'T' ? 'DATA' : 'data'))
}

function dictPayload(dict, items) {
  return {
    id: dict.id,
    name: dict.name,
    source: dict.source || 'local',
    items,
    datasourceId: dict.datasourceId || '',
    typeTable: dict.typeTable || '',
    typeCodeColumn: dict.typeCodeColumn || '',
    typeNameColumn: dict.typeNameColumn || '',
    typeCode: dict.typeCode || '',
    typeName: dict.typeName || '',
    relationSet: !!dict.relationSet,
    valueTable: dict.valueTable || '',
    valueTypeColumn: dict.valueTypeColumn || '',
    codeColumn: dict.codeColumn || '',
    labelColumn: dict.labelColumn || '',
    linkKind: dict.linkKind || '',
    linkCodes: Array.isArray(dict.linkCodes) ? dict.linkCodes.slice() : [],
    datasetId: dict.datasetId || '',
    url: dict.url || '',
    method: dict.method || '',
    contentType: dict.contentType || '',
    body: dict.body || '',
    jsonPath: dict.jsonPath || '',
    codeField: dict.codeField || '',
    labelField: dict.labelField || '',
    headers: dict.headers
  }
}

function itemCount(dict) {
  if (dict.id === selectedId.value && valueLinked(dict) && liveState.value === 'ok') return liveItems.value.length
  if (!valueLinked(dict) && (dict.typeTable || dict.typeCode || isTypeTableName(dict.valueTable))) return 0
  return dict.items.length
}

function selectDict(dict) {
  if (selectedId.value === dict.id) return
  selectedId.value = dict.id
  checkedCodes.value = []
  itemKeyword.value = ''
  refreshLive(dict)
}

function toggleOne(code, event) {
  if (event.target.checked) {
    if (!checkedCodes.value.includes(code)) checkedCodes.value = checkedCodes.value.concat(code)
    return
  }
  checkedCodes.value = checkedCodes.value.filter((item) => item !== code)
}

function toggleAll(event) {
  const visible = filteredItems.value.map((row) => row.code)
  if (event.target.checked) {
    checkedCodes.value = Array.from(new Set(checkedCodes.value.concat(visible)))
    return
  }
  const hide = new Set(visible)
  checkedCodes.value = checkedCodes.value.filter((code) => !hide.has(code))
}

function openCreateDict() {
  dictEditor.value = { creating: true, id: '', name: '' }
}

function openEditDict(dict) {
  const target = dict || selected.value
  if (!target) return
  selectDict(target)
  dictEditor.value = { creating: false, id: target.id, name: target.name }
}

function openItem(row) {
  if (!selected.value || selected.value.source === 'table') return
  if (!row) {
    itemEditor.value = { creating: true, originalCode: '', code: '', label: '' }
    return
  }
  itemEditor.value = { creating: false, originalCode: row.code, code: row.code, label: row.label }
}

async function loadAll(preferId) {
  try {
    const resp = await api.listDicts()
    const data = resp.data || {}
    dicts.value = (data.items || []).map(normalize)
    const want = preferId || selectedId.value
    if (want && dicts.value.some((item) => item.id === want)) {
      selectedId.value = want
    } else {
      selectedId.value = dicts.value[0] ? dicts.value[0].id : ''
      checkedCodes.value = []
    }
    await refreshLive(dicts.value.find((item) => item.id === selectedId.value) || null)
  } catch (e) {
    notify('加载失败：' + (e.message || e))
  }
}

let liveToken = 0
async function refreshLive(dict) {
  const token = ++liveToken
  if (!valueLinked(dict)) {
    liveItems.value = []
    liveState.value = ''
    liveError.value = ''
    return
  }
  liveState.value = 'loading'
  liveError.value = ''
  try {
    const resp = await api.testDict(dictPayload(dict, dict.items))
    if (token !== liveToken) return
    const data = resp.data || {}
    if (data.error) {
      liveState.value = 'error'
      liveError.value = data.error
      liveItems.value = []
      return
    }
    liveItems.value = (data.items || []).map((row) => ({
      code: row?.code == null ? '' : String(row.code),
      label: row?.label == null ? '' : String(row.label)
    })).filter((row) => row.code || row.label)
    liveState.value = 'ok'
  } catch (e) {
    if (token !== liveToken) return
    liveState.value = 'error'
    liveError.value = e.message || String(e)
    liveItems.value = []
  }
}

async function persist(payload, message) {
  saving.value = true
  try {
    const resp = await api.saveDict(payload)
    const data = resp.data || {}
    if (data.error) {
      notify('保存失败：' + data.error)
      return false
    }
    await loadAll(payload.id)
    notify(message)
    return true
  } catch (e) {
    notify('保存失败：' + (e.message || e))
    return false
  } finally {
    saving.value = false
  }
}

async function saveDict() {
  const form = dictEditor.value
  if (!form) return
  const id = (form.id || '').trim()
  const name = (form.name || '').trim()
  if (!name) {
    notify('请填写名称')
    return
  }
  if (!id) {
    notify('请填写编码')
    return
  }
  const current = dicts.value.find((item) => item.id === id)
  if (form.creating && current) {
    notify('编码「' + id + '」已经有了')
    return
  }
  const items = form.creating || !current
    ? []
    : current.items.map((row) => ({ code: row.code, label: row.label }))
  const payload = current && !form.creating
    ? dictPayload({ ...current, name }, items)
    : { id, name, source: 'local', items }
  const ok = await persist(payload, '✓ 已保存「' + name + '」')
  if (ok) dictEditor.value = null
}

async function saveItem() {
  const form = itemEditor.value
  const dict = selected.value
  if (!form || !dict) return
  const code = (form.code || '').trim()
  const label = (form.label || '').trim()
  if (!code || !label) {
    notify('请填写编码和名称')
    return
  }
  const items = dict.items.map((row) => ({ code: row.code, label: row.label }))
  if (items.some((row) => row.code === code && row.code !== form.originalCode)) {
    notify('编码「' + code + '」已经有了')
    return
  }
  if (form.creating) {
    items.push({ code, label })
  } else {
    const index = items.findIndex((row) => row.code === form.originalCode)
    if (index < 0) {
      notify('这条已经不在了，请刷新后再试')
      return
    }
    items[index] = { code, label }
  }
  const ok = await persist(
    dictPayload(dict, items),
    form.creating ? '✓ 已添加「' + label + '」' : '✓ 已保存「' + label + '」'
  )
  if (ok) {
    itemEditor.value = null
    checkedCodes.value = [code]
  }
}

async function removeDict(dict) {
  const target = dict || selected.value
  if (!target || target.builtin) return
  if (!window.confirm('删除字典「' + (target.name || target.id) + '」？报表里这个字段会恢复成原始编码。')) return
  try {
    const resp = await api.deleteDict(target.id)
    const data = resp.data || {}
    if (data.error) {
      notify('删除失败：' + data.error)
      return
    }
    const next = (data.items || []).map(normalize)
    dicts.value = next
    if (!next.some((item) => item.id === selectedId.value)) {
      selectedId.value = next[0] ? next[0].id : ''
      checkedCodes.value = []
    }
    await refreshLive(next.find((item) => item.id === selectedId.value) || null)
    notify('✓ 已删除「' + (target.name || target.id) + '」')
  } catch (e) {
    notify('删除失败：' + (e.message || e))
  }
}

async function removeItems(rows) {
  const dict = selected.value
  if (!dict || dict.source === 'table' || !rows.length) return
  const codes = rows.map((row) => row.code)
  const text = codes.length === 1
    ? '删除条目「' + (rows[0].label || rows[0].code) + '」？'
    : '删除选中的 ' + codes.length + ' 条？'
  if (!window.confirm(text)) return
  const drop = new Set(codes)
  const items = dict.items
    .filter((row) => !drop.has(row.code))
    .map((row) => ({ code: row.code, label: row.label }))
  const ok = await persist(
    dictPayload(dict, items),
    codes.length === 1 ? '✓ 已删除' : '✓ 已删除 ' + codes.length + ' 条'
  )
  if (ok) checkedCodes.value = checkedCodes.value.filter((code) => !drop.has(code))
}

function linkPick(dict) {
  if (!dict || dict.source !== 'table') return ''
  if (dict.linkKind === 'rows') return 'rows'
  if (dict.linkKind === 'all' || !dict.typeCode) return 'all'
  return 'group:' + dict.typeCode
}

function openLink(dict) {
  selectDict(dict)
  const valueOn = valueLinked(dict)
  const typeTable = boundTypeTable(dict)
  const table = typeTable || (valueOn ? (dict.valueTable || '') : '')
  const sameTable = valueOn && table && dict.valueTable
      && table.toLowerCase() === String(dict.valueTable).toLowerCase()
  const typeCode = dict.typeCode || boundTypeCode(dict)
  const pick = sameTable ? linkPick(dict) : (typeCode ? 'group:' + typeCode : '')
  linkEditor.value = linkForm(dict, {
    purpose: 'type',
    table,
    codeColumn: (sameTable ? dict.codeColumn : '') || dict.typeCodeColumn || '',
    labelColumn: (sameTable ? dict.labelColumn : '') || dict.typeNameColumn || '',
    filterColumn: sameTable ? (dict.valueTypeColumn || '') : '',
    filterSet: sameTable && (dict.linkKind === 'all' || dict.linkKind === 'rows' || !!dict.valueTypeColumn),
    dataPick: pick,
    preferValue: pick.indexOf('group:') === 0 ? typeCode : '',
    checkedCodes: sameTable && Array.isArray(dict.linkCodes) ? dict.linkCodes.slice() : [],
    wasLinked: !!table
  })
  loadLinkSources()
}

function openRelation(dict) {
  const target = dict || selected.value
  if (!target) return
  selectDict(target)
  const configured = valueLinked(target)
  const typeCode = boundTypeCode(target)
  linkEditor.value = linkForm(target, {
    purpose: 'relation',
    table: configured ? (target.valueTable || '') : '',
    suggestTable: configured ? '' : suggestDataTableName(boundTypeTable(target)),
    codeColumn: configured ? (target.codeColumn || '') : '',
    labelColumn: configured ? (target.labelColumn || '') : '',
    filterColumn: configured ? (target.valueTypeColumn || '') : '',
    filterSet: configured,
    dataPick: configured ? linkPick(target) : '',
    preferValue: typeCode,
    typeCode,
    checkedCodes: configured && Array.isArray(target.linkCodes) ? target.linkCodes.slice() : [],
    wasLinked: configured
  })
  loadLinkSources()
}

function linkForm(dict, extra) {
  return Object.assign({
    dictId: dict.id,
    name: dict.name,
    purpose: 'type',
    datasourceId: dict.datasourceId || 'default',
    sources: [{ id: 'default', name: '项目默认数据源' }],
    tableKeyword: '',
    dataKeyword: '',
    tables: [],
    table: '',
    suggestTable: '',
    columns: [],
    codeColumn: '',
    labelColumn: '',
    filterColumn: '',
    filterSet: false,
    groups: [],
    rows: [],
    grouped: false,
    truncated: false,
    total: 0,
    dataPick: '',
    preferValue: '',
    typeCode: '',
    checkedCodes: [],
    loadingTables: false,
    loadingData: false,
    tableError: '',
    dataError: '',
    error: '',
    wasLinked: false
  }, extra)
}

async function loadLinkSources() {
  const form = linkEditor.value
  if (!form) return
  try {
    const resp = await api.listDatasources()
    const sources = [{ id: 'default', name: '项目默认数据源' }]
    for (const source of resp.data || []) {
      if (!source || source.type === 'api') continue
      sources.push({ id: source.id, name: source.name || source.id })
    }
    if (!sources.some((source) => source.id === form.datasourceId)) {
      sources.push({ id: form.datasourceId, name: form.datasourceId })
    }
    form.sources = sources
  } catch (e) {
    form.sources = [{ id: 'default', name: '项目默认数据源' }]
  }
  await loadLinkTables()
  const current = linkEditor.value
  if (!current) return
  const listed = (current.tables || []).find((table) => {
    const name = table.name.toLowerCase()
    return (current.table && name === String(current.table).toLowerCase())
        || (!current.table && current.suggestTable && name === current.suggestTable.toLowerCase())
  })
  if (listed) current.table = listed.name
  if (current.table) await loadLinkData()
}

async function changeLinkSource(id) {
  const form = linkEditor.value
  if (!form) return
  form.datasourceId = id
  form.table = ''
  form.tables = []
  form.columns = []
  form.groups = []
  form.rows = []
  form.dataPick = ''
  form.checkedCodes = []
  form.codeColumn = ''
  form.labelColumn = ''
  form.filterColumn = ''
  form.filterSet = false
  form.tableError = ''
  form.dataError = ''
  await loadLinkTables()
}

let linkToken = 0

async function loadLinkTables() {
  const form = linkEditor.value
  if (!form) return
  const token = ++linkToken
  form.loadingTables = true
  form.tableError = ''
  try {
    const resp = await api.browseDict({ datasourceId: form.datasourceId })
    if (token !== linkToken || linkEditor.value !== form) return
    const data = resp.data || {}
    if (data.error) {
      form.tableError = data.error
      form.tables = []
      return
    }
    form.tables = data.tables || []
  } catch (e) {
    if (token !== linkToken || linkEditor.value !== form) return
    form.tableError = e.message || String(e)
    form.tables = []
  } finally {
    if (token === linkToken && linkEditor.value === form) form.loadingTables = false
  }
}

function chooseTable(name) {
  const form = linkEditor.value
  if (!form || form.table === name) return
  form.table = name
  form.codeColumn = ''
  form.labelColumn = ''
  form.filterColumn = ''
  form.filterSet = false
  form.typeColumnFixed = false
  form.dataPick = ''
  form.checkedCodes = []
  form.dataKeyword = ''
  form.error = ''
  if (form.purpose === 'relation' && form.typeCode) form.preferValue = form.typeCode
  loadLinkData()
}

function onFilterChange() {
  const form = linkEditor.value
  if (!form) return
  form.filterSet = true
  form.dataPick = ''
  form.checkedCodes = []
  form.error = ''
  loadLinkData()
}

async function loadLinkData() {
  const form = linkEditor.value
  if (!form || !form.table) return
  const token = ++linkToken
  form.loadingData = true
  form.dataError = ''
  try {
    const resp = await api.browseDict({
      datasourceId: form.datasourceId,
      table: form.table,
      codeColumn: form.codeColumn,
      labelColumn: form.labelColumn,
      filterColumn: form.filterColumn,
      filterSet: form.filterSet
    })
    if (token !== linkToken || linkEditor.value !== form) return
    const data = resp.data || {}
    if (data.error) {
      form.dataError = data.error
      form.groups = []
      form.rows = []
      return
    }
    form.columns = data.columns || []
    form.codeColumn = data.codeColumn || form.codeColumn
    form.labelColumn = data.labelColumn || form.labelColumn
    form.filterColumn = data.filterColumn || ''
    form.groups = data.groups || []
    form.rows = data.rows || []
    form.grouped = !!data.grouped
    form.truncated = !!data.truncated
    form.total = data.total || 0
    if (form.purpose !== 'relation' && isTypeTableName(form.table) && !form.typeColumnFixed) {
      const typeColumn = (form.columns || []).find((column) => /^(dict_type|dicttype|type_code|typecode)$/i.test(column))
      if (typeColumn && form.codeColumn !== typeColumn) {
        form.typeColumnFixed = true
        form.codeColumn = typeColumn
        const nameColumn = (form.columns || []).find((column) => /^(dict_name|dictname|dict_label|dictlabel|name)$/i.test(column))
        if (nameColumn) form.labelColumn = nameColumn
        form.filterColumn = typeColumn
        form.filterSet = true
        loadLinkData()
        return
      }
    }
    if (form.preferValue) {
      const want = String(form.preferValue)
      const group = (form.groups || []).find((item) => String(item.value) === want || String(item.hint) === want)
      if (group) form.dataPick = 'group:' + group.value
      form.preferValue = ''
    }
  } catch (e) {
    if (token !== linkToken || linkEditor.value !== form) return
    form.dataError = e.message || String(e)
  } finally {
    if (token === linkToken && linkEditor.value === form) form.loadingData = false
  }
}

function toggleLinkCode(code, event) {
  const form = linkEditor.value
  if (!form) return
  if (event.target.checked) {
    if (!form.checkedCodes.includes(code)) form.checkedCodes = form.checkedCodes.concat(code)
    return
  }
  form.checkedCodes = form.checkedCodes.filter((item) => item !== code)
}

function checkVisibleRows(checked) {
  const form = linkEditor.value
  if (!form) return
  const visible = filteredRows.value.map((row) => row.code)
  if (checked) {
    form.checkedCodes = Array.from(new Set(form.checkedCodes.concat(visible)))
    return
  }
  const hide = new Set(visible)
  form.checkedCodes = form.checkedCodes.filter((code) => !hide.has(code))
}

async function saveLink() {
  const form = linkEditor.value
  const dict = dicts.value.find((item) => item.id === form?.dictId)
  if (!form || !dict) return
  if (!form.table) {
    form.error = '请选择表名'
    return
  }
  if (!form.codeColumn || !form.labelColumn) {
    form.error = '请选择编码列和名称列'
    return
  }
  if (form.codeColumn === form.labelColumn) {
    form.error = '编码列和名称列要选不同的列'
    return
  }
  if (!form.dataPick) {
    form.error = '请选择数据'
    return
  }
  let linkKind = 'all'
  let typeCode = ''
  let filterColumn = ''
  let linkCodes = []
  if (form.dataPick === 'rows') {
    if (!form.checkedCodes.length) {
      form.error = '请勾选数据'
      return
    }
    linkKind = 'rows'
    linkCodes = form.checkedCodes.slice()
  } else if (form.dataPick.indexOf('group:') === 0) {
    if (!form.filterColumn) {
      form.error = '请选择区分列，用来分开同一张表里的数据'
      return
    }
    linkKind = 'column'
    typeCode = form.dataPick.slice('group:'.length)
    filterColumn = form.filterColumn
  }
  const picked = pickedType(form)
  const pickedCount = pickedGroupCount(form)
  const sameTableValues = form.purpose !== 'relation' && isTypeTableName(form.table)
      && (pickedCount > 1 || (form.dataPick === 'rows' && form.checkedCodes.length > 1))
  if (form.purpose !== 'relation' && isTypeTableName(form.table) && !sameTableValues) {
    if (!picked) {
      form.error = '这是类型表，请选择一条字典。报表上的编码和名称请到右侧「关系配置」里指定'
      return
    }
    const payload = dictPayload(dict, valueLinked(dict) ? dict.items : [])
    payload.datasourceId = form.datasourceId === 'default' ? '' : form.datasourceId
    payload.typeTable = form.table
    payload.typeCodeColumn = form.dataPick.indexOf('group:') === 0 ? (form.filterColumn || form.codeColumn) : form.codeColumn
    payload.typeNameColumn = form.labelColumn
    payload.typeCode = picked.code
    payload.typeName = picked.name
    if (!valueLinked(dict)) {
      payload.source = 'local'
      payload.relationSet = false
      payload.valueTable = ''
      payload.codeColumn = ''
      payload.labelColumn = ''
      payload.valueTypeColumn = ''
      payload.linkKind = ''
      payload.linkCodes = []
      payload.items = []
    }
    form.error = ''
    const ok = await persist(payload, '✓ 已关联类型「' + picked.name + '」。请在右侧配置取值关系')
    if (ok) linkEditor.value = null
    return
  }
  if (form.purpose === 'relation' && linkKind === 'all') {
    const knownType = boundTypeCode(dict)
    const typeTable = boundTypeTable(dict)
    if (knownType && typeTable && typeTable !== form.table) {
      form.error = '请选择和左侧类型对应的那一组数据，例如 ' + knownType
      return
    }
  }
  const payload = dictPayload(dict, dict.items)
  payload.source = 'table'
  payload.relationSet = true
  payload.datasourceId = form.datasourceId === 'default' ? '' : form.datasourceId
  payload.valueTable = form.table
  payload.codeColumn = form.codeColumn
  payload.labelColumn = form.labelColumn
  payload.valueTypeColumn = filterColumn
  payload.typeCode = typeCode || boundTypeCode(dict) || ''
  payload.linkKind = linkKind
  payload.linkCodes = linkCodes
  const typeTable = boundTypeTable(dict)
  if (!payload.typeTable && typeTable && typeTable !== form.table) payload.typeTable = typeTable
  if (!payload.typeCodeColumn && isTypeTableName(dict.valueTable)) payload.typeCodeColumn = dict.codeColumn || ''
  if (!payload.typeNameColumn && isTypeTableName(dict.valueTable)) payload.typeNameColumn = dict.labelColumn || ''
  if (!payload.typeName) payload.typeName = boundTypeName(dict)
  if (form.purpose !== 'relation' && picked) {
    payload.typeTable = form.table
    payload.typeCodeColumn = form.filterColumn || form.codeColumn
    payload.typeNameColumn = form.labelColumn
    payload.typeName = picked.name
  }
  form.error = ''
  saving.value = true
  try {
    const preview = await api.testDict(payload)
    const data = preview.data || {}
    if (data.error) {
      form.error = data.error
      return
    }
    payload.items = data.items || []
    const count = payload.items.length
    const message = form.purpose === 'relation'
      ? '✓ 已配置取值，读到 ' + count + ' 条'
      : '✓ 已关联「' + form.table + '」，读到 ' + count + ' 条'
    const ok = await persist(payload, message)
    if (ok) linkEditor.value = null
  } catch (e) {
    form.error = e.message || String(e)
  } finally {
    saving.value = false
  }
}

function pickedGroup(form) {
  if (!form || form.dataPick.indexOf('group:') !== 0) return null
  const value = form.dataPick.slice('group:'.length)
  return (form.groups || []).find((item) => String(item.value) === value) || null
}

function pickedGroupCount(form) {
  const group = pickedGroup(form)
  return group && group.count ? Number(group.count) : 0
}

function pickedType(form) {
  const group = pickedGroup(form)
  if (group) {
    const code = String(group.value)
    return { code, name: group.label ? group.label : code }
  }
  if (form.dataPick === 'rows' && form.checkedCodes.length === 1) {
    const code = form.checkedCodes[0]
    const row = (form.rows || []).find((item) => item.code === code)
    return { code, name: row && row.label ? row.label : code }
  }
  return null
}

async function unlinkDict() {
  const form = linkEditor.value
  const dict = dicts.value.find((item) => item.id === form?.dictId)
  if (!form || !dict) return
  const relation = form.purpose === 'relation'
  const table = relation ? (dict.valueTable || '取值表') : (boundTypeTable(dict) || '这张表')
  const text = relation
    ? '解除取值关系？右侧不再从表里读显示值，左侧关联的字典类型还保留。'
    : '解除和「' + table + '」的关联？'
  if (!window.confirm(text)) return
  const payload = dictPayload(dict, relation ? [] : dict.items)
  payload.source = 'local'
  payload.relationSet = false
  payload.valueTable = ''
  payload.codeColumn = ''
  payload.labelColumn = ''
  payload.valueTypeColumn = ''
  payload.linkKind = ''
  payload.linkCodes = []
  payload.items = []
  if (!relation) {
    payload.datasourceId = ''
    payload.typeTable = ''
    payload.typeCodeColumn = ''
    payload.typeNameColumn = ''
    payload.typeCode = ''
    payload.typeName = ''
  }
  const ok = await persist(payload, '✓ 已解除关联')
  if (ok) linkEditor.value = null
}

let toastTimer = null
function notify(msg) {
  toast.value = msg
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { toast.value = '' }, 3200)
}

onMounted(() => loadAll())
</script>
