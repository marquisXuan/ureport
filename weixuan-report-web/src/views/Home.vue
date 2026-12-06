<template>
  <div class="home-page">
    <div class="page-heading">
      <h1>报表管理</h1>
      <p>查看、创建、编辑、预览与管理报表</p>
    </div>

    <div class="hp-content-wrap">
      <div class="hp-panel">
        <div class="hp-toolbar">
          <div class="hp-search">
            <input v-model="keyword" @keyup.enter="doSearch" placeholder="请输入报表名称搜索" />
            <button @click="doSearch" title="搜索">
              <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2">
                <circle cx="10.5" cy="10.5" r="6.5"/><path d="M15.5 15.5L21 21" stroke-linecap="round"/>
              </svg>
            </button>
          </div>
          <select v-model="filterCategory" class="hp-filter-select" title="按分类筛选">
            <option value="">全部分类</option>
            <option value="__uncategorized__">未分类</option>
            <option v-for="c in flatCategories" :key="c.id" :value="c.id">{{ c.indent }}{{ c.name }}</option>
          </select>
          <div class="hp-view-toggle">
            <button :class="{ active: view === 'card' }" @click="view = 'card'">▦ 卡片</button>
            <button :class="{ active: view === 'table' }" @click="view = 'table'">☰ 表格</button>
          </div>
          <div class="hp-toolbar-spacer"></div>
          <button class="hp-btn primary" @click="openNewDialog">＋ 新建报表</button>
          <button class="hp-btn" @click="triggerImport">⇩ 导入</button>
          <button class="hp-btn" @click="categoryDialog = true">▤ 分类</button>
          <button class="hp-btn" @click="loadReports">⟳ 刷新</button>
          <input ref="fileInput" type="file" accept=".xls,.xlsx" class="hp-hidden-input" @change="onImportFile" />
        </div>

        <!-- 卡片视图 -->
        <div v-if="view === 'card'" class="hp-card-grid">
          <div v-for="r in pagedReports" :key="r.file" class="hp-report-card" @click="design(r)" title="单击打开设计器">
            <div class="hp-thumb">
              <svg viewBox="0 0 48 56" class="hp-excel-icon" aria-hidden="true">
                <path fill="#2563eb" d="M4 2h26l14 14v38a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z"/>
                <path fill="#1d4ed8" d="M30 2l14 14H30z"/>
                <rect x="10" y="22" width="14" height="14" rx="1.5" fill="#fff"/>
                <path fill="#2563eb" d="M14 24h6v3h-6zm0 5h6v3h-6zm1-11h4l5 11h-4l-1-2h-4l-1 2h-4z"/>
                <rect x="27" y="22" width="11" height="14" rx="1" fill="#fff" opacity=".92"/>
                <path stroke="#2563eb" stroke-width="1" d="M27 27h11M27 32h11M31 22v14"/>
              </svg>
              <span v-if="r.builtin" class="hp-builtin-tag">内置</span>
              <span v-if="r.categoryName" class="hp-category-tag" :title="'分类：' + r.categoryName">{{ r.categoryName }}</span>
            </div>
            <div class="hp-card-foot">
              <span class="hp-card-name" :title="r.name">{{ r.displayName }}</span>
              <div class="hp-card-actions">
                <button title="设计" @click.stop="design(r)">✎</button>
                <button title="删除" v-if="!r.builtin" @click.stop="remove(r)">
                  <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                    <path d="M4 7h16M9 7V4h6v3M6 7l1 14h10l1-14"/>
                  </svg>
                </button>
                <div class="hp-more-wrap">
                  <button title="更多" @click.stop="toggleMore(r.file)">⋯</button>
                  <div v-if="moreOpen === r.file" class="hp-more-menu" @click.stop>
                    <button @click="preview(r)">▷ 预览报表</button>
                    <button v-if="!r.builtin && r.file.startsWith('db:')" @click="openCategory(r)">▤ 设置分类</button>
                    <button v-if="!r.builtin && r.file.startsWith('db:')" @click="openVersions(r)">↶ 版本历史</button>
                    <button @click="exportFile(r, 'pdf')">📕 导出 PDF</button>
                    <button @click="exportFile(r, 'word')">📘 导出 Word</button>
                    <button @click="exportFile(r, 'excel')">📗 导出 Excel</button>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <div v-if="!pagedReports.length" class="hp-empty">
            <div class="hp-empty-ico">▤</div>
            <p>暂无报表</p>
            <span>点击「新建报表」开始创建，或导入 Excel 文件</span>
          </div>
        </div>

        <!-- 表格视图 -->
        <div v-else class="hp-table-wrap">
          <table class="hp-table">
            <thead>
              <tr>
                <th>报表名称</th><th>类型</th><th>分类</th><th>更新时间</th><th>来源</th><th class="hp-col-ops">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="r in pagedReports" :key="r.file">
                <td><span class="hp-file-ico">▤</span>{{ r.displayName }}</td>
                <td><span class="hp-type-tag">{{ typeText(r.reportType) }}</span></td>
                <td>
                  <button v-if="!r.builtin && r.file.startsWith('db:')" class="hp-link hp-cat-link" @click="openCategory(r)">{{ r.categoryName || '未分类' }}</button>
                  <span v-else>{{ r.categoryName || '—' }}</span>
                </td>
                <td>{{ r.updateText }}</td>
                <td>{{ r.providerName }}</td>
                <td class="hp-col-ops">
                  <button class="hp-link" @click="design(r)">设计</button>
                  <button class="hp-link" @click="preview(r)">预览</button>
                  <button class="hp-link" v-if="!r.builtin && r.file.startsWith('db:')" @click="openVersions(r)">版本</button>
                  <button class="hp-link" @click="exportFile(r, 'pdf')">导出</button>
                  <button class="hp-link danger" v-if="!r.builtin" @click="remove(r)">删除</button>
                </td>
              </tr>
              <tr v-if="!pagedReports.length"><td colspan="6" class="hp-table-empty">暂无报表数据</td></tr>
            </tbody>
          </table>
        </div>

        <div class="hp-pager">
          <span class="hp-total">共 {{ filteredReports.length }} 条</span>
          <div class="hp-pager-ctrl">
            <button :disabled="page <= 1" @click="page--">‹</button>
            <button v-for="n in totalPages" :key="n" :class="{ active: page === n }" @click="page = n">{{ n }}</button>
            <button :disabled="page >= totalPages" @click="page++">›</button>
          </div>
          <select class="hp-page-size" v-model="pageSize">
            <option :value="10">10条/页</option>
            <option :value="20">20条/页</option>
            <option :value="50">50条/页</option>
          </select>
        </div>
      </div>
    </div>

    <!-- 新建报表弹窗 -->
    <div v-if="newDialog" class="hp-modal-mask" @click.self="newDialog = false">
      <div class="hp-modal">
        <div class="hp-modal-head"><span>新建报表</span><button class="hp-modal-x" @click="newDialog = false">×</button></div>
        <div class="hp-modal-body">
          <label>报表名称</label>
          <input v-model="newName" ref="newNameInput" placeholder="例如：损益目录" @keyup.enter="createReport" />
          <label class="hp-label-gap">报表类型</label>
          <div class="type-radio-group">
            <label :class="{ active: newType === 'custom' }"><input type="radio" value="custom" v-model="newType" /> 自定义报表</label>
            <label :class="{ active: newType === 'preset' }"><input type="radio" value="preset" v-model="newType" /> 预置报表</label>
            <label :class="{ active: newType === 'builtin' }"><input type="radio" value="builtin" v-model="newType" /> 内置报表</label>
          </div>
          <label class="hp-label-gap">所属分类</label>
          <select v-model="newCategoryId">
            <option value="">未分类</option>
            <option v-for="c in flatCategories" :key="c.id" :value="c.id">{{ c.indent }}{{ c.name }}</option>
          </select>
          <p class="hp-modal-tip">预置/内置报表会显示在「预置模板」页供复用；默认创建自定义报表。</p>
        </div>
        <div class="hp-modal-foot">
          <button class="hp-btn" @click="newDialog = false">取消</button>
          <button class="hp-btn primary" @click="createReport" :disabled="creating">{{ creating ? '创建中…' : '确定' }}</button>
        </div>
      </div>
    </div>

    <VersionModal v-if="versionFile" :file="versionFile" @close="versionFile = ''" @rolled="loadReports" />
    <CategoryModal v-if="categoryDialog" @close="categoryDialog = false" @changed="onCategoryChanged" />

    <!-- 设置报表分类弹窗 -->
    <div v-if="categoryTarget" class="hp-modal-mask" @click.self="categoryTarget = null">
      <div class="hp-modal hp-modal-sm">
        <div class="hp-modal-head"><span>设置分类 · {{ categoryTarget.displayName }}</span><button class="hp-modal-x" @click="categoryTarget = null">×</button></div>
        <div class="hp-modal-body">
          <label>所属分类</label>
          <select v-model="categoryTarget.categoryId">
            <option value="">未分类</option>
            <option v-for="c in flatCategories" :key="c.id" :value="c.id">{{ c.indent }}{{ c.name }}</option>
          </select>
        </div>
        <div class="hp-modal-foot">
          <button class="hp-btn" @click="categoryTarget = null">取消</button>
          <button class="hp-btn primary" @click="saveCategoryForReport" :disabled="savingCategory">{{ savingCategory ? '保存中…' : '确定' }}</button>
        </div>
      </div>
    </div>

    <div v-if="toast" class="toast">{{ toast }}</div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'
import { createEmptyReport } from '../utils/reportModel'
import { tableToXml } from '../utils/serializer'
import VersionModal from '../components/designer/VersionModal.vue'
import CategoryModal from '../components/designer/CategoryModal.vue'

const router = useRouter()
const keyword = ref('')
const searchTerm = ref('')
const filterCategory = ref('')
const categories = ref([])
const view = ref('card')
const page = ref(1)
const pageSize = ref(10)
const reports = ref([])
const defaultPrefix = ref('db:')   // 新建报表默认存储后端，由 loadReports 从 providers 推导
const moreOpen = ref(null)
const versionFile = ref('')
const categoryDialog = ref(false)
const toast = ref('')
const newDialog = ref(false)
const newName = ref('')
const newType = ref('custom')
const newCategoryId = ref('')
const categoryTarget = ref(null)
const savingCategory = ref(false)
const newNameInput = ref(null)
const creating = ref(false)
const fileInput = ref(null)

// 新建报表的空白模板：与设计器默认一致（10 行 × 11 列 A~K）
const BLANK_XML = tableToXml(createEmptyReport())

const BUILTIN_TEMPLATES = [
  { file: 'classpath:template/template.weixuan.xml', name: 'template.weixuan.xml', displayName: '示例报表', desc: '系统内置的标准报表模板' },
  { file: 'classpath:template/archive/file-catalog.weixuan.xml', name: 'file-catalog.weixuan.xml', displayName: '文件目录', desc: '档案文件目录' },
  { file: 'classpath:template/archive/volume-catalog.weixuan.xml', name: 'volume-catalog.weixuan.xml', displayName: '卷内目录', desc: '档案卷内目录' },
  { file: 'classpath:template/archive/box-catalog.weixuan.xml', name: 'box-catalog.weixuan.xml', displayName: '盒内目录', desc: '档案盒内目录' },
  { file: 'classpath:template/archive/backup-note.weixuan.xml', name: 'backup-note.weixuan.xml', displayName: '备考表', desc: '档案备考表' },
  { file: 'classpath:template/archive/spine-label.weixuan.xml', name: 'spine-label.weixuan.xml', displayName: '脊背签', desc: '档案脊背签' },
  { file: 'classpath:template/archive/cover-label.weixuan.xml', name: 'cover-label.weixuan.xml', displayName: '面签', desc: '档案面签' }
].map((t) => ({ ...t, reportType: 'builtin', updateText: '内置', providerName: '系统内置', builtin: true }))

async function loadReports() {
  moreOpen.value = null
  try {
    const resp = await api.loadReportProviders()
    const list = []
    const providers = Array.isArray(resp.data) ? resp.data : []
    // 默认存储前缀：优先数据库(db:)，其次文件(file:)，避免写死
    const dbP = providers.find((p) => (p.prefix || '') === 'db:')
    const fileP = providers.find((p) => (p.prefix || '') === 'file:')
    defaultPrefix.value = (dbP && !dbP.disabled) ? 'db:' : (fileP ? 'file:' : (providers[0]?.prefix || 'file:'))
    for (const p of providers) {
      const prefix = p.prefix || ''
      for (const f of (p.reportFiles || [])) {
        const full = prefix + f.name
        list.push({
          file: full,
          name: f.name,
          displayName: f.name.replace(/\.weixuan\.xml$/i, ''),
          reportType: f.reportType || 'custom',
          categoryId: f.categoryId || '',
          categoryName: f.categoryName || '',
          updateText: formatDate(f.updateDate),
          providerName: p.name || prefix,
          builtin: f.reportType === 'builtin'
        })
      }
    }
    list.push(...BUILTIN_TEMPLATES.filter((t) => !list.some((r) => r.displayName === t.displayName)))
    reports.value = list
    if (page.value > totalPages.value) page.value = Math.max(1, totalPages.value)
  } catch (e) {
    notify('加载报表列表失败：' + (e.message || e))
  }
}

async function loadCategories() {
  try { categories.value = (await api.adminCategories()).data || [] }
  catch (e) { /* 分类加载失败不阻断报表列表 */ }
}

// 分类下拉的扁平化（带缩进）
const flatCategories = computed(() => {
  const out = []
  const walk = (parent, depth) => {
    for (const c of categories.value.filter(x => (x.parentId || '') === parent).sort((a, b) => (a.sortNo || 0) - (b.sortNo || 0))) {
      out.push({ ...c, indent: '　'.repeat(depth) + (depth ? '└ ' : '') })
      walk(c.id, depth + 1)
    }
  }
  walk('', 0)
  return out
})
// 选中父分类时，连同子分类下的报表一起显示
function categoryIdsUnder(id) {
  const ids = [id]
  let changed = true
  while (changed) {
    changed = false
    for (const c of categories.value) {
      if (c.parentId && ids.indexOf(c.parentId) >= 0 && ids.indexOf(c.id) < 0) { ids.push(c.id); changed = true }
    }
  }
  return ids
}
function typeText(t) { return t === 'preset' ? '预置' : t === 'builtin' ? '内置' : '报表' }

function formatDate(v) {
  if (!v) return '—'
  const s = String(v)
  return s.length >= 16 ? s.slice(0, 16) : s
}

function doSearch() { searchTerm.value = keyword.value.trim(); page.value = 1 }
const filteredReports = computed(() => {
  let list = reports.value
  if (filterCategory.value) {
    if (filterCategory.value === '__uncategorized__') {
      list = list.filter((r) => !r.categoryId)
    } else {
      const ids = categoryIdsUnder(filterCategory.value)
      list = list.filter((r) => ids.indexOf(r.categoryId) >= 0)
    }
  }
  if (!searchTerm.value) return list
  const q = searchTerm.value.toLowerCase()
  return list.filter((r) => r.displayName.toLowerCase().includes(q) || r.name.toLowerCase().includes(q))
})
const totalPages = computed(() => Math.max(1, Math.ceil(filteredReports.value.length / pageSize.value)))
const pagedReports = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return filteredReports.value.slice(start, start + pageSize.value)
})

function design(r) {
  // 单击报表 → 在新标签页打开设计器，并传递友好名称
  const href = router.resolve({ path: '/designer', query: { _u: r.file, name: r.displayName } }).href
  window.open(href, '_blank')
}
function preview(r) {
  moreOpen.value = null
  const href = router.resolve({ path: '/designer', query: { _u: r.file, name: r.displayName, preview: '1' } }).href
  window.open(href, '_blank')
}
function exportFile(r, type) { moreOpen.value = null; window.open(api.exportUrl(type, { _u: r.file }), '_blank') }
function toggleMore(file) { moreOpen.value = moreOpen.value === file ? null : file }
function openVersions(r) { moreOpen.value = null; versionFile.value = r.file }

function openCategory(r) {
  moreOpen.value = null
  categoryTarget.value = { file: r.file, displayName: r.displayName, categoryId: r.categoryId || '' }
}
async function saveCategoryForReport() {
  if (!categoryTarget.value) return
  savingCategory.value = true
  try {
    await api.setReportCategory(categoryTarget.value.file, categoryTarget.value.categoryId)
    notify('✓ 已设置分类')
    categoryTarget.value = null
    await loadReports()
  } catch (e) { notify('设置失败：' + (e.message || e)) }
  finally { savingCategory.value = false }
}
async function onCategoryChanged() {
  await loadCategories()
  await loadReports()
}

async function remove(r) {
  if (!window.confirm(`确定删除报表「${r.displayName}」吗？此操作不可恢复。`)) return
  try {
    await api.deleteReportFile(r.file)
    notify('✓ 已删除 ' + r.displayName)
    await loadReports()
  } catch (e) { notify('删除失败：' + (e.message || e)) }
}

async function openNewDialog() {
  newName.value = ''
  newType.value = 'custom'
  newCategoryId.value = ''
  newDialog.value = true
  await nextTick()
  newNameInput.value?.focus()
}
async function createReport() {
  let name = newName.value.trim()
  if (!name) { notify('请输入报表名称'); return }
  if (!/\.weixuan\.xml$/i.test(name)) name += '.weixuan.xml'
  const file = defaultPrefix.value + name
  creating.value = true
  try {
    await api.saveReportFile(file, BLANK_XML, newType.value)
    if (newCategoryId.value) await api.setReportCategory(file, newCategoryId.value)
    newDialog.value = false
    notify('✓ 已创建 ' + name)
    keyword.value = ''; searchTerm.value = ''
    await loadReports()
    page.value = 1
  } catch (e) { notify('创建失败：' + (e.message || e)) }
  finally { creating.value = false }
}

function triggerImport() { fileInput.value?.click() }
async function onImportFile(e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file) return
  notify('正在导入…')
  try {
    const resp = await api.importExcel(file)
    const result = typeof resp.data === 'string' ? JSON.parse(resp.data) : resp.data
    if (result.result) {
      notify('✓ 导入成功，正在打开设计器（请另存为报表）')
      setTimeout(() => router.push({ path: '/designer', query: { _u: 'classpath:template/template.weixuan.xml' } }), 500)
    } else {
      notify('导入失败：' + (result.errorInfo || '未知错误'))
    }
  } catch (err) { notify('导入失败：' + (err.message || err)) }
}

let toastTimer = null
function notify(msg) {
  toast.value = msg
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { toast.value = '' }, 3200)
}

onMounted(() => { loadReports(); loadCategories() })
</script>
