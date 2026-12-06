<template>
  <div class="mgmt-page dict-page">
    <div class="page-heading">
      <h1>字典配置</h1>
      <p>左边选字典，右边维护编码和名称。设计器里把字段类型选成「字典」后，报表会按这里的条目把编码换成名称。字段没有单独指定时，只有字段名和字典编码相同才会自动替换。</p>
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
                </td>
                <td class="mono-cell">{{ dict.id }}</td>
                <td class="col-count">{{ dict.items.length }}</td>
                <td>{{ dict.updateTime || '—' }}</td>
                <td class="hp-col-ops" @click.stop>
                  <button class="hp-link" @click="openEditDict(dict)">修改</button>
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
        </div>
        <div class="mgmt-toolbar dict-toolbar">
          <div class="hp-search">
            <input v-model="itemKeyword" placeholder="编码或名称" :disabled="!selected" />
          </div>
          <button v-if="itemKeyword" class="hp-btn small" @click="itemKeyword = ''">重置</button>
          <div class="hp-toolbar-spacer"></div>
          <button class="hp-btn small primary" :disabled="!selected" @click="openItem()">新增</button>
          <button class="hp-btn small success" :disabled="checkedItems.length !== 1" @click="openItem(checkedItems[0])">修改</button>
          <button class="hp-btn small danger" :disabled="!checkedItems.length" @click="removeItems(checkedItems)">删除</button>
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
                  <button class="hp-link" @click="openItem(row)">修改</button>
                  <button class="hp-link danger" @click="removeItems([row])">删除</button>
                </td>
              </tr>
              <tr v-if="!selected">
                <td colspan="5" class="hp-table-empty">先在左侧选择一个字典</td>
              </tr>
              <tr v-else-if="!filteredItems.length">
                <td colspan="5" class="hp-table-empty">{{ itemKeyword ? '没有匹配的条目' : '还没有条目，点「新增」添加' }}</td>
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

const filteredItems = computed(() => {
  const rows = selected.value ? selected.value.items : []
  const text = itemKeyword.value.trim().toLowerCase()
  if (!text) return rows
  return rows.filter((row) =>
    row.code.toLowerCase().includes(text) || row.label.toLowerCase().includes(text)
  )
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
    updateTime: item.updateTime || ''
  }
}

function selectDict(dict) {
  if (selectedId.value === dict.id) return
  selectedId.value = dict.id
  checkedCodes.value = []
  itemKeyword.value = ''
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
  if (!selected.value) return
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
  } catch (e) {
    notify('加载失败：' + (e.message || e))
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
  const ok = await persist({
    id,
    name,
    source: 'local',
    items
  }, '✓ 已保存「' + name + '」')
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
  const ok = await persist({
    id: dict.id,
    name: dict.name,
    source: 'local',
    items
  }, form.creating ? '✓ 已添加「' + label + '」' : '✓ 已保存「' + label + '」')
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
    notify('✓ 已删除「' + (target.name || target.id) + '」')
  } catch (e) {
    notify('删除失败：' + (e.message || e))
  }
}

async function removeItems(rows) {
  const dict = selected.value
  if (!dict || !rows.length) return
  const codes = rows.map((row) => row.code)
  const text = codes.length === 1
    ? '删除条目「' + (rows[0].label || rows[0].code) + '」？'
    : '删除选中的 ' + codes.length + ' 条？'
  if (!window.confirm(text)) return
  const drop = new Set(codes)
  const items = dict.items
    .filter((row) => !drop.has(row.code))
    .map((row) => ({ code: row.code, label: row.label }))
  const ok = await persist({
    id: dict.id,
    name: dict.name,
    source: 'local',
    items
  }, codes.length === 1 ? '✓ 已删除' : '✓ 已删除 ' + codes.length + ' 条')
  if (ok) checkedCodes.value = checkedCodes.value.filter((code) => !drop.has(code))
}

let toastTimer = null
function notify(msg) {
  toast.value = msg
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { toast.value = '' }, 3200)
}

onMounted(() => loadAll())
</script>
